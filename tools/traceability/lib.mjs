// Acceptance-criteria traceability (ADR-0009): pure functions, no I/O, no dependencies.
//
//   specs + test results  ->  AC -> tests matrix  +  errors that fail the build

export const EVIDENCE_FORMAT = "plainledger-evidence/v1";
export const STATUSES = ["draft", "approved", "in-progress", "done"];

const AC_ID = String.raw`[A-Z][A-Z0-9]*-AC-\d{2,}`;
const AC_DEFINITION = new RegExp(String.raw`^\s*[-*]\s+(~~)?\*\*(${AC_ID})\*\*`);
// Looser than AC_ID on purpose: catches single-digit IDs such as FOUND-AC-1, which are not valid.
const AC_ID_LIKE = /[A-Z][A-Z0-9]*-AC-\d+/g;
const AC_REFERENCE = new RegExp(String.raw`\[(${AC_ID}(?:\s*,\s*${AC_ID})*)\]`, "g");
const HEADING = /^(#{1,6})\s/;
const AC_SECTION_HEADING = /^#{2,3}\s+Acceptance criteria\b/i;
const LIST_ITEM_OR_TABLE_ROW = /^\s*([-*+]|\d+[.)]|\|)\s?/;

/**
 * Parses a spec.md: front matter (`id`, `title`, `prefix`, `status`) and acceptance criteria,
 * which are list items starting with a bold ID. A struck-through item (`~~**X-AC-01**~~`) is retired:
 * still a known ID, no longer required.
 *
 * Inside the "Acceptance criteria" section (with its sub-sections), a list item or table row that
 * mentions an AC ID without being a definition (a numbered list, a table, a colon inside the bold, a
 * single-digit ID) is reported in `malformed`: it looks like an AC but would never be enforced. Plain
 * text, such as a continuation line that refers to another AC, is not. Line numbers are 1-based and
 * count the front matter.
 */
export function parseSpec(markdown, path) {
  const frontMatter = {};
  const lines = markdown.split(/\r?\n/);
  let bodyStart = 0;
  if (lines[0]?.trim() === "---") {
    const end = lines.indexOf("---", 1);
    if (end > 0) {
      for (const line of lines.slice(1, end)) {
        const match = line.match(/^([A-Za-z_]+):\s*(.*)$/);
        if (match) frontMatter[match[1]] = match[2].trim().replace(/^["']|["']$/g, "");
      }
      bodyStart = end + 1;
    }
  }
  const criteria = [];
  const malformed = [];
  let sectionLevel = 0; // heading level of the Acceptance criteria section we are in, 0 outside it
  for (let index = bodyStart; index < lines.length; index++) {
    const line = lines[index];
    const heading = line.match(HEADING);
    if (heading) {
      const level = heading[1].length;
      if (AC_SECTION_HEADING.test(line)) sectionLevel = level;
      else if (sectionLevel > 0 && level <= sectionLevel) sectionLevel = 0; // sub-sections stay inside
      continue;
    }
    const definition = line.match(AC_DEFINITION);
    if (definition) {
      criteria.push({ id: definition[2], retired: Boolean(definition[1]), line: index + 1 });
    } else if (sectionLevel > 0 && LIST_ITEM_OR_TABLE_ROW.test(line)) {
      for (const [id] of line.matchAll(AC_ID_LIKE)) malformed.push({ id, line: index + 1 });
    }
  }
  return {
    path,
    id: frontMatter.id ?? "",
    title: frontMatter.title ?? path,
    prefix: frontMatter.prefix ?? "",
    status: frontMatter.status ?? "",
    criteria,
    malformed,
  };
}

/** Extracts AC IDs written as `[FOUND-AC-01]` or `[FOUND-AC-01, FOUND-AC-02]` in a test name. */
export function criteriaInName(name) {
  const ids = [];
  for (const match of name.matchAll(AC_REFERENCE)) {
    ids.push(...match[1].split(",").map((id) => id.trim()));
  }
  return [...new Set(ids)];
}

/** Parses evidence written by the backend's TraceabilityListener. Returns null for other JSON. */
export function parseEvidenceJson(text, source) {
  let data;
  try {
    data = JSON.parse(text);
  } catch {
    return null;
  }
  if (data?.format !== EVIDENCE_FORMAT || !Array.isArray(data.results)) return null;
  return data.results.map((result) => ({
    test: result.test,
    status: result.status,
    criteria: result.criteria ?? [],
    source,
  }));
}

/**
 * Parses JUnit XML (Vitest, node:test, Playwright). AC IDs come from `[ID]` in the test name.
 * Returns the test cases that reference at least one AC, and every failed test case: a file that
 * fails to load is reported as one failed test case without an AC, and must not vanish.
 */
export function parseJUnitXml(xml, source) {
  const results = [];
  const testcase = /<testcase\b([^>]*?)(?:\/>|>([\s\S]*?)<\/testcase>)/g;
  for (const match of xml.matchAll(testcase)) {
    const attributes = Object.fromEntries(
      [...match[1].matchAll(/([\w:-]+)\s*=\s*"([^"]*)"/g)].map(([, key, value]) => [key, decodeXml(value)]),
    );
    const name = attributes.name ?? "";
    const criteria = criteriaInName(name);
    const body = match[2] ?? "";
    const status = /<(failure|error)\b/.test(body) ? "failed" : /<skipped\b/.test(body) ? "skipped" : "passed";
    if (criteria.length === 0 && status !== "failed") continue;
    // node:test uses the constant classname "test"; it adds nothing to the name.
    const classname = attributes.classname && attributes.classname !== "test" ? attributes.classname : "";
    const test = classname ? `${classname} > ${name}` : name;
    results.push({ test, status, criteria, source });
  }
  return results;
}

function decodeXml(value) {
  return value.replace(/&(#x[0-9a-f]+|#\d+|lt|gt|amp|quot|apos);/gi, (entity, code) => {
    const named = { lt: "<", gt: ">", amp: "&", quot: '"', apos: "'" }[code.toLowerCase()];
    if (named) return named;
    const point = code[1].toLowerCase() === "x" ? parseInt(code.slice(2), 16) : parseInt(code.slice(1), 10);
    return String.fromCodePoint(point);
  });
}

/**
 * Builds the AC -> tests matrix and the list of errors.
 *
 * Errors (always): invalid status, duplicate AC ID, AC prefix not matching its spec, an AC ID in the
 * Acceptance criteria section that is not a definition, a test referencing an unknown AC, any failed test.
 * Errors (specs with status `done` only): no ACs at all, an active AC without a passing test.
 */
export function evaluate(specs, results) {
  const errors = [];
  const known = new Map();

  for (const spec of specs) {
    if (spec.criteria.length > 0 && !STATUSES.includes(spec.status)) {
      errors.push(`${spec.path}: status "${spec.status}" must be one of ${STATUSES.join(", ")}`);
    }
    if (spec.status === "done" && spec.prefix && spec.criteria.length === 0) {
      errors.push(`${spec.path}: status is done but the spec has no acceptance criteria`);
    }
    for (const { id, line } of spec.malformed ?? []) {
      errors.push(
        `${spec.path}:${line}: ${id} is in the Acceptance criteria section but is not an AC definition ` +
          `(expected "- **${id}** — ..." with an ID of at least two digits), so it would never be enforced`,
      );
    }
    for (const criterion of spec.criteria) {
      if (known.has(criterion.id)) {
        errors.push(`${criterion.id} is defined twice: ${known.get(criterion.id).spec.path} and ${spec.path}`);
        continue;
      }
      if (!criterion.id.startsWith(`${spec.prefix}-AC-`)) {
        errors.push(`${criterion.id} in ${spec.path} does not match the spec's prefix "${spec.prefix}"`);
      }
      known.set(criterion.id, { spec, criterion, tests: [] });
    }
  }

  for (const result of results) {
    if (result.status === "failed" && result.criteria.length === 0) {
      errors.push(`test failed: ${result.test} (${result.source})`);
    }
    for (const id of result.criteria) {
      const entry = known.get(id);
      if (!entry) {
        errors.push(`${result.test} (${result.source}) references unknown acceptance criterion ${id}`);
        continue;
      }
      entry.tests.push(result);
      if (result.status === "failed") {
        errors.push(`${id}: test failed: ${result.test}`);
      }
    }
  }

  const rows = [...known.values()].map(({ spec, criterion, tests }) => {
    const passing = tests.filter((t) => t.status === "passed");
    const failing = tests.filter((t) => t.status === "failed");
    const enforced = spec.status === "done" && !criterion.retired;
    let state;
    if (criterion.retired) state = "retired";
    else if (failing.length > 0) state = "failing";
    else if (passing.length > 0) state = "covered";
    else state = enforced ? "missing" : "pending";
    if (state === "missing") errors.push(`${criterion.id} (${spec.path}, done) has no passing test`);
    return { spec, id: criterion.id, state, tests };
  });

  return { rows, errors: [...new Set(errors)] };
}

const ICONS = { covered: "✅ covered", failing: "❌ failing", missing: "❌ missing", pending: "⏳ pending", retired: "➖ retired" };

/** Renders the matrix and errors as GitHub-flavored markdown. */
export function renderMarkdown({ rows, errors }, evidenceCount) {
  const out = ["# Acceptance criteria traceability", ""];
  const bySpec = Map.groupBy(rows, (row) => row.spec.path);
  const active = rows.filter((r) => r.state !== "retired");
  const covered = active.filter((r) => r.state === "covered").length;
  out.push(`**${covered} / ${active.length}** acceptance criteria covered by passing tests · ${evidenceCount} result files read`, "");

  for (const [, specRows] of bySpec) {
    const spec = specRows[0].spec;
    const enforcement = spec.status === "done" ? "enforced" : "reported only";
    out.push(`## ${spec.id} — ${spec.title} · \`${spec.status}\` (${enforcement})`, "");
    out.push("| AC | State | Passing tests |", "|---|---|---|");
    for (const row of specRows) {
      out.push(`| ${row.id} | ${ICONS[row.state]} | ${passingTests(row.tests) || "—"} |`);
    }
    out.push("");
  }

  if (errors.length > 0) {
    out.push(`## ❌ ${errors.length} error(s)`, "", ...errors.map((e) => `- ${e}`), "");
  } else {
    out.push("No errors.", "");
  }
  return out.join("\n");
}

/** One entry per test; parameterized and property tests run many times and are shown with a count. */
function passingTests(tests) {
  const counts = new Map();
  for (const t of tests.filter((t) => t.status === "passed")) {
    const name = t.test.replace(/^com\.plainledger\./, "");
    counts.set(name, (counts.get(name) ?? 0) + 1);
  }
  return [...counts].map(([name, n]) => `\`${name}\`${n > 1 ? ` ×${n}` : ""}`).join("<br>");
}
