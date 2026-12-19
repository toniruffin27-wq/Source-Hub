(function (root) {
  var REPOS = {
    "sevz": "sevz",
    "sourcebots": "sourcebots",
    "great source ai": "great-source-ai",
    "great-source-ai": "great-source-ai",
    "source music": "source-music",
    "source-music": "source-music",
    "source hub": "Source-Hub",
    "source-hub": "Source-Hub"
  };
  function applyReplace(content, find, replace) {
    if (typeof content !== "string" || typeof find !== "string" || typeof replace !== "string") return null;
    if (!find || find === replace || content.indexOf(find) < 0) return null;
    return content.split(find).join(replace);
  }
  function safePath(path) {
    return typeof path === "string" && path.length > 0 && path.indexOf("..") < 0 && path.charAt(0) !== "/" && path.indexOf("\\") < 0 && path.indexOf(" ") < 0 && /^[A-Za-z0-9._/-]+$/.test(path);
  }
  function namedRepo(text) {
    var low = String(text || "").toLowerCase();
    var keys = ["great source ai", "source music", "source hub", "sourcebots", "source-music", "great-source-ai", "source-hub", "sevz"];
    for (var i = 0; i < keys.length; i++) if (low.indexOf(keys[i]) >= 0) return REPOS[keys[i]];
    return "";
  }
  function allowedRepo(name) {
    return /^[A-Za-z0-9._-]+$/.test(name || "");
  }
  function planCommand(text, state) {
    state = state || { repo: "", path: "", find: "", replace: "" };
    var raw = String(text || "").trim();
    var low = raw.toLowerCase();
    var one = raw.match(/^change\s+(\S+)\s+(\S+)\s+find\s+([\s\S]+?)\s+replace\s+([\s\S]+)$/i);
    if (one) {
      var repo = namedRepo(one[1]) || one[1];
      if (!allowedRepo(repo) || !safePath(one[2])) return { handled: true, say: "That file path is not allowed.", state: state };
      return { handled: true, ready: true, state: state, action: { type: "edit", repo: repo, path: one[2], find: one[3], replace: one[4] } };
    }
    if (low === "cloud" || low.indexOf("cloud ") === 0) {
      return { handled: true, ready: true, state: state, action: { type: "cloud", text: raw.replace(/^cloud\s*/i, "") || "check" } };
    }
    var browse = raw.match(/^browse\s+(https:\/\/\S+)(?:\s+click\s+([\s\S]+))?$/i);
    if (browse) {
      var click = browse[2] ? browse[2].trim() : "";
      if (click.length > 80) return { handled: true, say: "That click text is too long.", state: state };
      return { handled: true, ready: true, state: state, action: { type: "cloud", text: "browse " + browse[1] + (click ? " click " + click : "") } };
    }
    var mail = raw.match(/^email\s+(\S+@\S+)\s+([\s\S]+)$/i);
    if (mail) return { handled: true, ready: true, state: state, action: { type: "mail", to: mail[1], subject: "Source Hub", body: mail[2] } };
    if (/^file\s+\S+$/i.test(raw) && state.repo) {
      var path = raw.split(/\s+/)[1];
      if (!safePath(path)) return { handled: true, say: "That file path is not allowed.", state: state };
      state.path = path;
      return { handled: true, say: "File " + path + ". Say find, then the exact text.", state: state };
    }
    if (low.indexOf("find ") === 0 && state.repo && state.path) {
      state.find = raw.slice(5);
      return { handled: true, say: "Say replace, then the new text.", state: state };
    }
    if (low.indexOf("replace ") === 0 && state.repo && state.path && state.find) {
      state.replace = raw.slice(8);
      return { handled: true, ready: true, state: state, action: { type: "edit", repo: state.repo, path: state.path, find: state.find, replace: state.replace } };
    }
    var repoOnly = namedRepo(raw);
    if ((low.indexOf("change") >= 0 || low.indexOf("fix") >= 0) && repoOnly) {
      state.repo = repoOnly;
      state.path = "";
      state.find = "";
      state.replace = "";
      return { handled: true, say: "Edit the file in " + repoOnly + ". Say file, then the path.", state: state };
    }
    return { handled: false, state: state };
  }
  function parseModel(text) {
    var raw = String(text || "").trim();
    var start = raw.indexOf("{");
    var end = raw.lastIndexOf("}");
    if (start < 0 || end <= start) return { say: raw, action: null };
    try {
      var obj = JSON.parse(raw.slice(start, end + 1));
      var action = obj.action || null;
      if (action && action.type === "edit" && (!safePath(action.path) || !action.find || !allowedRepo(action.repo))) action = null;
      if (action && action.type === "open" && String(action.url || "").indexOf("https://") !== 0) action = null;
      return { say: String(obj.say || ""), action: action };
    } catch (e) {
      return { say: raw, action: null };
    }
  }
  root.SourceActions = { applyReplace: applyReplace, planCommand: planCommand, parseModel: parseModel, safePath: safePath, namedRepo: namedRepo };
})(typeof globalThis !== "undefined" ? globalThis : this);
