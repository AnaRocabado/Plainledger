// Container checks for the Docker Compose stack (`make up`, then `make smoke`). Needs the docker CLI.
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { describe, it } from "node:test";

describe("compose stack", () => {
  it("runs every service as a non-root user (NFR-1)", () => {
    for (const service of ["db", "backend", "web"]) {
      const uid = execFileSync("docker", ["compose", "exec", "-T", service, "id", "-u"], { encoding: "utf8" }).trim();
      assert.notEqual(uid, "0", `${service} runs as root`);
    }
  });
});
