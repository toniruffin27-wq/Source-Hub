import fs from "fs";
import vm from "vm";
import { goalFromInbox, chooseLink, safeHttps } from "./browse.mjs";

const ctx = {};
ctx.globalThis = ctx;
vm.runInNewContext(fs.readFileSync("app/src/main/assets/www/actions.js", "utf8"), ctx);
const A = ctx.SourceActions;
let failed = 0;
function assert(name, cond) {
  if (!cond) { console.error("FAIL " + name); failed += 1; }
  else console.log("ok " + name);
}
assert("replace", A.applyReplace("hello world", "world", "tablet") === "hello tablet");
assert("missing", A.applyReplace("hello", "nope", "x") === null);
assert("same", A.applyReplace("hello", "hello", "hello") === null);
const edit = A.planCommand("change sevz app/src/main/assets/www/index.html find hello replace goodbye", {});
assert("edit", edit.ready && edit.action.path === "app/src/main/assets/www/index.html" && edit.action.replace === "goodbye");
const bad = A.planCommand("change sevz ../secret find a replace b", {});
assert("path", bad.ready !== true);
const ask = A.planCommand("change Great Source AI", {});
assert("ask", ask.handled && ask.state.repo === "great-source-ai" && ask.ready !== true);
const cloud = A.planCommand("cloud run the check", {});
assert("cloud", cloud.ready && cloud.action.type === "cloud" && cloud.action.text === "run the check");
const model = A.parseModel('{"say":"I will edit it.","action":{"type":"edit","repo":"sourcebots","path":"README.md","find":"a","replace":"b"}}');
assert("model", model.action && model.action.repo === "sourcebots" && model.say === "I will edit it.");
const sneaky = A.parseModel('{"say":"no","action":{"type":"edit","repo":"sevz","path":"../x","find":"a","replace":"b"}}');
assert("sneaky", sneaky.action === null);
assert("browse", A.planCommand("browse https://example.com/docs click Sign in", {}).action.text === "browse https://example.com/docs click Sign in");
assert("goal", goalFromInbox("find the public page about the tablet").ok === true && goalFromInbox("find the public page about the tablet").url === "");
assert("goal-check", goalFromInbox("run the check").ok === false);
assert("goal-url", goalFromInbox("browse https://example.com/docs click Sign in").url === "https://example.com/docs");
assert("goal-private", goalFromInbox("open https://127.0.0.1/secret").ok === false);
assert("safe-http", safeHttps("http://example.com").ok === false);
const picked = chooseLink("samsung tablet manual", [
  { text: "Privacy policy", href: "https://example.com/privacy" },
  { text: "Samsung tablet manual", href: "https://example.com/manual" }
]);
assert("choose", picked && picked.href === "https://example.com/manual");
if (failed) process.exit(1);
console.log("actions clear");
