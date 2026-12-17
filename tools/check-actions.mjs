import fs from "fs";
import vm from "vm";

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
if (failed) process.exit(1);
console.log("actions clear");
