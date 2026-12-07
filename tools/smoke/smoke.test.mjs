// Smoke tests against a running stack (`make up`, then `make smoke`).
// They go through the web origin, exactly like a browser: Nginx -> backend -> PostgreSQL.
import assert from "node:assert/strict";
import { describe, it } from "node:test";

const BASE_URL = process.env.BASE_URL ?? "http://localhost:3000";
const PRINCIPLE = "Show the real numbers, not the flattering ones.";

async function get(path) {
  const response = await fetch(new URL(path, BASE_URL), { redirect: "manual" });
  return { response, body: await response.text() };
}

/** The built app: Vite's production build references a hashed bundle, never the source entry point. */
function assertServesTheBuiltApp({ response, body }) {
  assert.equal(response.status, 200);
  assert.match(response.headers.get("content-type") ?? "", /^text\/html/);
  assert.match(body, /<title>Plainledger<\/title>/);
  assert.match(body, /<div id="root"><\/div>/);
  assert.match(body, /<script type="module" crossorigin src="\/assets\/index-[\w-]+\.js"><\/script>/);
  assert.doesNotMatch(body, /\/src\/main\.tsx/);
}

describe(`stack at ${BASE_URL}`, () => {
  it("[FOUND-AC-01] serves the built web app at the root URL", async () => {
    assertServesTheBuiltApp(await get("/"));
  });

  it("[FOUND-AC-01] serves the same app for client-side routes, nested ones included", async () => {
    const root = await get("/");

    for (const path of ["/portfolio", "/portfolio/BTC"]) {
      const deepLink = await get(path);
      assertServesTheBuiltApp(deepLink);
      assert.equal(deepLink.body, root.body, `${path} must serve the same document as /`);
    }
  });

  it("[FOUND-AC-08] serves a bundle that renders the product name and the guiding principle", async () => {
    const { body: html } = await get("/");
    const bundlePath = html.match(/src="(\/assets\/index-[\w-]+\.js)"/)?.[1];
    assert.ok(bundlePath, "index.html references the bundle");

    const { response, body: bundle } = await get(bundlePath);

    assert.equal(response.status, 200);
    assert.match(response.headers.get("content-type") ?? "", /javascript/);
    assert.ok(bundle.includes("Plainledger"), "the bundle contains the product name");
    assert.ok(bundle.includes(PRINCIPLE), "the bundle contains the guiding principle");
  });

  it("[FOUND-AC-02] reports health UP, including the database, through the web origin", async () => {
    const { response, body } = await get("/actuator/health");

    assert.equal(response.status, 200);
    const health = JSON.parse(body);
    assert.equal(health.status, "UP");
    assert.equal(health.components?.db?.status, "UP");
  });

  it("[FOUND-AC-05] proxies /api to the backend, which answers unknown paths with Problem Details", async () => {
    const { response, body } = await get("/api/does-not-exist");

    assert.equal(response.status, 404);
    assert.match(response.headers.get("content-type") ?? "", /^application\/problem\+json/);
    assert.equal(JSON.parse(body).status, 404);
  });

  it("redirects relative to the web origin and does not reveal the server version", async () => {
    for (const path of ["/api", "/assets"]) {
      const { response } = await get(path);
      assert.equal(response.status, 301, path);
      assert.equal(response.headers.get("location"), `${path}/`, path);
      assert.equal(response.headers.get("server"), "nginx", path);
    }
  });

  it("keeps every other Actuator endpoint unreachable from outside", async () => {
    for (const path of ["/actuator", "/actuator/", "/actuator/info", "/actuator/env", "/actuator/health/db"]) {
      const { response } = await get(path);
      assert.equal(response.status, 404, path);
    }
  });
});
