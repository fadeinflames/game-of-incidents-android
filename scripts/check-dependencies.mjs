import fs from "node:fs";
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";

const read = (file) => fs.readFileSync(file, "utf8").replaceAll("\r\n", "\n");
const pkg = JSON.parse(read("terminal/package.json"));
const lock = JSON.parse(read("terminal/package-lock.json")).packages;
assert.deepEqual(pkg.dependencies, lock[""].dependencies);
for (const [name, entry] of Object.entries(lock)) {
  if (!name) continue;
  assert.match(entry.version, /^\d+\.\d+\.\d+$/);
  assert.equal(new URL(entry.resolved).origin, "https://registry.npmjs.org");
  assert.match(entry.integrity, /^sha512-[A-Za-z0-9+/=]+$/);
  assert.equal(entry.license, "MIT");
}
const sources = execFileSync("git", ["ls-files", "-z", "*.kt", "*.kts", "*.toml", "*.js", "*.mjs", "*.yml", "*.sh"], {encoding: "utf8"});
for (const file of sources.split("\0").filter(Boolean)) {
  const text = read(file);
  assert.ok(text.endsWith("\n") && !/[ \t]+$/m.test(text), "Fix whitespace in " + file);
  if (file.endsWith(".kt")) assert.ok(!text.includes("\t"), "Use spaces in " + file);
  if (file.endsWith(".toml") || file.endsWith(".kts")) {
    assert.doesNotMatch(text, /(?:\d\.\+|latest\.(?:release|integration)|-SNAPSHOT|mavenLocal\()/);
  }
  if (file.startsWith(".github/workflows/")) {
    for (const action of text.matchAll(/uses:\s*(\S+)/g)) assert.match(action[1], /@[a-f0-9]{40}$/);
  }
}
console.log("Source formatting, dependency pins and workflow references checked");
