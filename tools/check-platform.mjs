import fs from "node:fs";
import vm from "node:vm";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const code = fs.readFileSync(path.join(root, "app/src/main/assets/www/platform.js"), "utf8");
const context = {};
vm.createContext(context);
vm.runInContext(code, context, { filename: "platform.js" });
if (!context.SourcePlatform) {
  console.error("SourcePlatform did not load");
  process.exit(1);
}
const report = context.SourcePlatform.selfCheck();
if (!report.ok) {
  console.error("Missing " + report.missing.length + ": " + report.missing.join(", "));
  process.exit(1);
}
const pass = process.argv[2] || "1";
console.log("Check pass " + pass + " clear. " + report.count + " controls.");
