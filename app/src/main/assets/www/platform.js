(function (root) {
  "use strict";

  var CONNECTORS = [
    { id: "gmail", name: "Gmail", home: "https://mail.google.com", kind: "mail" },
    { id: "gcalendar", name: "Google Calendar", home: "https://calendar.google.com", kind: "calendar" },
    { id: "gdrive", name: "Google Drive", home: "https://drive.google.com", kind: "browser" },
    { id: "gdocs", name: "Google Docs", home: "https://docs.google.com", kind: "browser" },
    { id: "gslides", name: "Google Slides", home: "https://docs.google.com/presentation", kind: "browser" },
    { id: "outlook", name: "Outlook", home: "https://outlook.office.com", kind: "mail" },
    { id: "teams", name: "Microsoft Teams", home: "https://teams.microsoft.com", kind: "meeting" },
    { id: "onedrive", name: "OneDrive", home: "https://onedrive.live.com", kind: "browser" },
    { id: "sharepoint", name: "SharePoint", home: "https://www.office.com/launch/sharepoint", kind: "browser" },
    { id: "onenote", name: "OneNote", home: "https://www.onenote.com", kind: "browser" },
    { id: "granola", name: "Granola", home: "https://notes.granola.ai", kind: "browser" },
    { id: "slack", name: "Slack", home: "https://slack.com", kind: "slack" },
    { id: "notion", name: "Notion", home: "https://www.notion.so", kind: "browser" },
    { id: "linear", name: "Linear", home: "https://linear.app", kind: "linear" },
    { id: "github", name: "GitHub", home: "https://github.com", kind: "github" },
    { id: "sentry", name: "Sentry", home: "https://sentry.io", kind: "sentry" },
    { id: "pagerduty", name: "PagerDuty", home: "https://www.pagerduty.com", kind: "pagerduty" },
    { id: "greenhouse", name: "Greenhouse", home: "https://app.greenhouse.io", kind: "browser" },
    { id: "salesforce", name: "Salesforce", home: "https://login.salesforce.com", kind: "browser" },
    { id: "applehome", name: "Apple Home", home: "https://www.apple.com/home-app/", kind: "home" },
    { id: "reminders", name: "Reminders", home: "", kind: "reminder" },
    { id: "location", name: "Location", home: "", kind: "location" },
    { id: "contacts", name: "Contacts", home: "", kind: "contact" },
    { id: "alarms", name: "Alarms", home: "", kind: "alarm" },
    { id: "calendar", name: "Calendar", home: "", kind: "calendar" },
    { id: "actionbutton", name: "Action Button", home: "", kind: "action" },
    { id: "tailscale", name: "Tailscale", home: "https://login.tailscale.com", kind: "tailscale" },
    { id: "teamlogin", name: "Shared team login", home: "", kind: "teamlogin" },
    { id: "mcp", name: "MCP", home: "", kind: "mcp" },
    { id: "x", name: "X", home: "https://x.com", kind: "x" },
    { id: "onepassword", name: "1Password", home: "https://my.1password.com", kind: "onepassword" }
  ];

  function blankState() {
    var agents = {};
    ["Eve", "SEVZ", "SourceBots", "Great Source AI", "Source Music"].forEach(function (name, i) {
      agents[name] = { inbox: [], screen: "s" + i, team: name !== "Eve" };
    });
    return {
      seq: 5,
      current: "s0",
      sessions: {
        s0: { id: "s0", agent: "Eve", files: { "readme.txt": "Eve screen" }, history: [], held: "" },
        s1: { id: "s1", agent: "SEVZ", files: {}, history: [], held: "" },
        s2: { id: "s2", agent: "SourceBots", files: {}, history: [], held: "" },
        s3: { id: "s3", agent: "Great Source AI", files: {}, history: [], held: "" },
        s4: { id: "s4", agent: "Source Music", files: {}, history: [], held: "" }
      },
      agents: agents,
      messages: [],
      memories: [],
      skills: {},
      routines: [],
      cart: [],
      checkout: null,
      pages: {},
      apps: {},
      decks: {},
      meetings: [],
      calls: [],
      dnc: [],
      mailboxes: {},
      mailLog: [],
      approvals: { always: {}, once: false },
      rules: {
        personal: ["ask checkout", "ask dial", "ask mail", "ask http-post", "ask delete"],
        enterprise: []
      },
      policy: { allow: [], block: [] },
      certs: [],
      vaultIndex: [],
      connectors: {},
      flights: [],
      reservations: [],
      points: [],
      lists: [],
      media: [],
      transfers: [],
      prs: [],
      coding: [],
      woken: [],
      voiceNotes: [],
      watches: [],
      sharedFiles: {},
      actionPhrase: "",
      scenes: []
    };
  }

  function memoryStorage() {
    var data = {};
    return {
      get: function (k) { return Object.prototype.hasOwnProperty.call(data, k) ? data[k] : ""; },
      set: function (k, v) { data[k] = String(v); return "saved"; }
    };
  }

  function create(storage) {
    var state = blankState();
    if (storage && storage.get) {
      try {
        var parsed = JSON.parse(storage.get("state") || "");
        if (parsed && parsed.sessions && parsed.agents) state = parsed;
      } catch (e) { /* keep a fresh tablet */ }
    }

    function save() {
      if (storage && storage.set) storage.set("state", JSON.stringify(state));
    }
    function ensure() {
      var blank = blankState();
      ["agents", "sessions", "memories", "skills", "routines", "cart", "pages", "apps", "decks", "meetings", "calls", "dnc", "mailboxes", "mailLog", "vaultIndex", "connectors", "flights", "reservations", "points", "lists", "media", "transfers", "prs", "coding", "woken", "voiceNotes", "watches", "sharedFiles", "scenes"].forEach(function (key) {
        if (!state[key]) state[key] = blank[key];
      });
      if (!state.approvals) state.approvals = { always: {}, once: false };
      if (!state.approvals.always) state.approvals.always = {};
      if (!state.rules) state.rules = blank.rules;
      if (!state.policy) state.policy = { allow: [], block: [] };
      if (!state.certs) state.certs = [];
      if (!state.current || !state.sessions[state.current]) state.current = "s0";
      if (!state.sessions.s0) state.sessions.s0 = blank.sessions.s0;
    }
    function ok(extra) {
      var out = { ok: true };
      if (extra) Object.keys(extra).forEach(function (k) { out[k] = extra[k]; });
      save();
      return out;
    }
    function fail(error) { return { ok: false, error: error }; }
    function current() { ensure(); return state.sessions[state.current]; }
    function safeName(name) {
      var n = String(name || "").replace(/[^A-Za-z0-9._-]/g, "").slice(0, 48);
      if (!n || n.indexOf("..") !== -1) return "";
      return n;
    }
    function hostOf(url) {
      var m = String(url || "").match(/^https:\/\/([^\/:#?]+)/i);
      if (!m) return "";
      return m[1].toLowerCase().replace(/\.$/, "");
    }
    function privateHost(host) {
      if (!host) return true;
      if (host === "localhost" || host === "0.0.0.0" || host === "::1" || host === "[::1]") return true;
      if (host.endsWith(".local") || host.endsWith(".internal") || host === "metadata.google.internal") return true;
      if (/^127\./.test(host) || /^10\./.test(host) || /^192\.168\./.test(host) || /^169\.254\./.test(host)) return true;
      var m = host.match(/^172\.(\d+)\./);
      if (m && Number(m[1]) >= 16 && Number(m[1]) <= 31) return true;
      return false;
    }
    function blocked(url) {
      var host = hostOf(url);
      if (!host || privateHost(host)) return true;
      var list = state.policy.block || [];
      var i;
      for (i = 0; i < list.length; i++) {
        if (host === list[i] || host.endsWith("." + list[i])) return true;
      }
      var allow = state.policy.allow || [];
      if (!allow.length) return false;
      for (i = 0; i < allow.length; i++) {
        if (host === allow[i] || host.endsWith("." + allow[i])) return false;
      }
      return true;
    }
    function note(line) {
      var s = current();
      s.history.push(String(line).slice(0, 240));
      if (s.history.length > 80) s.history = s.history.slice(-80);
    }
    function heldError() {
      var s = current();
      if (s.held) return fail("held");
      return null;
    }
    function review(action) {
      var ent = state.rules.enterprise || [];
      var i;
      for (i = 0; i < ent.length; i++) {
        if (String(ent[i]).toLowerCase() === "deny " + action) return "deny";
      }
      if (state.approvals.always[action]) return "allow";
      if (state.approvals.once) return "once";
      var personal = state.rules.personal || [];
      for (i = 0; i < personal.length; i++) {
        var rule = String(personal[i]).toLowerCase();
        if (rule === "deny " + action) return "deny";
        if (rule === "allow " + action) return "allow";
        if (rule === "ask " + action) return "ask";
      }
      return "allow";
    }
    function guard(bridge, action, label, fn) {
      var decision = review(action);
      if (decision === "deny") return fail("denied by rule");
      if (decision === "once") {
        state.approvals.once = false;
        return fn();
      }
      if (decision === "allow") return fn();
      if (bridge && typeof bridge.approve === "function") {
        var ran = false;
        var result = null;
        bridge.approve(label + " Auto Review asked. Allow once, Always allow, or Deny.", function () {
          ran = true;
          result = fn();
        });
        if (ran) return result;
        return { ok: true, pending: true };
      }
      return fail("needs approval");
    }
    function digits(number) { return String(number || "").replace(/[^0-9+]/g, ""); }
    function onDnc(number) {
      var d = digits(number).replace(/^\+/, "");
      var i;
      for (i = 0; i < state.dnc.length; i++) {
        var item = String(state.dnc[i]).replace(/^\+/, "");
        if (item === d) return true;
        if (item.length >= 7 && d.length >= 7 && (item.slice(-d.length) === d || d.slice(-item.length) === item)) return true;
      }
      return false;
    }
    function token(bridge, id) {
      if (!bridge || !bridge.vaultGet) return "";
      return bridge.vaultGet("tok-" + id) || "";
    }
    function indexVault(key, kind, hint, scope) {
      state.vaultIndex = state.vaultIndex.filter(function (item) { return item.key !== key; });
      state.vaultIndex.push({ key: key, kind: kind, hint: hint || "", scope: scope || "personal" });
    }
    function findConnector(id) {
      var i;
      for (i = 0; i < CONNECTORS.length; i++) if (CONNECTORS[i].id === id) return CONNECTORS[i];
      return null;
    }
    function runSteps(steps, bridge) {
      var i;
      steps = steps || [];
      for (i = 0; i < steps.length && i < 40; i++) {
        var step = steps[i] || {};
        if (step.op === "remember") state.memories.push({ text: String(step.text || ""), at: Date.now() });
        if (step.op === "write") {
          var name = safeName(step.name);
          if (name) current().files[name] = String(step.text || "").slice(0, 100000);
        }
        if (step.op === "browse" && step.url && !blocked(step.url) && bridge.browse) bridge.browse(step.url);
        if (step.op === "book" && bridge.book) bridge.book(step.text || "Source Hub");
        if (step.op === "handoff" && step.to && state.agents[step.to]) {
          state.agents[step.to].inbox.push({ from: current().agent, text: String(step.text || ""), at: Date.now() });
        }
      }
      if (state.memories.length > 200) state.memories = state.memories.slice(-200);
    }
    function fire(source, bridge) {
      var notes = [];
      state.routines.forEach(function (routine) {
        if (routine.trigger && routine.trigger === source && state.skills[routine.skill]) {
          runSteps(state.skills[routine.skill].steps, bridge || {});
          routine.last = Date.now();
          notes.push(routine.name + " ran");
        }
      });
      return notes;
    }
    function grouped() {
      var map = {};
      state.cart.forEach(function (item) {
        if (!map[item.store]) map[item.store] = [];
        map[item.store].push(item);
      });
      return map;
    }
    function terminal(line) {
      var held = heldError();
      if (held) return held;
      var raw = String(line || "").trim();
      if (!raw) return fail("empty");
      if (/^sudo\b/i.test(raw)) return fail("sudo is not on this tablet");
      var space = raw.indexOf(" ");
      var cmd = space < 0 ? raw : raw.slice(0, space);
      var rest = space < 0 ? "" : raw.slice(space + 1);
      var s = current();
      note("$ " + raw.slice(0, 120));
      if (cmd === "help") return ok({ text: "help, ls, date, pwd, echo, cat, write, rm, sessions, whoami, memory, routines, history" });
      if (cmd === "ls") return ok({ text: Object.keys(s.files).join("\n") });
      if (cmd === "date") return ok({ text: new Date().toString() });
      if (cmd === "pwd") return ok({ text: "tablet://sessions/" + s.id });
      if (cmd === "echo") return ok({ text: rest });
      if (cmd === "whoami") return ok({ text: s.agent });
      if (cmd === "sessions") return ok({ text: Object.keys(state.sessions).join(" ") });
      if (cmd === "memory") return ok({ text: state.memories.map(function (m) { return m.text; }).join("\n") });
      if (cmd === "routines") return ok({ text: state.routines.map(function (r) { return r.name; }).join("\n") });
      if (cmd === "history") return ok({ text: s.history.join("\n") });
      if (cmd === "cat") {
        var name = safeName(rest.trim());
        if (!name || s.files[name] == null) return fail("missing");
        return ok({ text: s.files[name] });
      }
      if (cmd === "write") {
        var cut = rest.indexOf(" ");
        if (cut < 1) return fail("write name text");
        var wname = safeName(rest.slice(0, cut));
        if (!wname) return fail("bad name");
        s.files[wname] = rest.slice(cut + 1).slice(0, 100000);
        return ok({ text: "saved" });
      }
      if (cmd === "rm") {
        return guard({}, "delete", "Remove " + rest, function () {
          var rname = safeName(rest.trim());
          if (!rname || s.files[rname] == null) return fail("missing");
          delete s.files[rname];
          return ok({ text: "removed" });
        });
      }
      return fail("unknown command");
    }

    function openConnector(c, bridge) {
      state.connectors[c.id] = state.connectors[c.id] || { connected: false };
      if (c.kind === "calendar" || c.kind === "reminder") {
        if (bridge.book) bridge.book(c.name);
        if (c.home && bridge.browse && !blocked(c.home)) bridge.browse(c.home);
        return ok({ via: "calendar", id: c.id });
      }
      if (c.kind === "alarm") {
        if (bridge.alarm) bridge.alarm(8, 0, "Source Hub");
        return ok({ via: "alarm", id: c.id });
      }
      if (c.kind === "contact") {
        if (bridge.contact) bridge.contact("Source Hub", "");
        return ok({ via: "contact", id: c.id });
      }
      if (c.kind === "location") {
        var where = bridge.where ? bridge.where() : "";
        state.points.push({ note: "location " + where, at: Date.now() });
        return ok({ via: "location", where: where, id: c.id });
      }
      if (c.kind === "tailscale") {
        var status = bridge.tailscale ? bridge.tailscale() : "browser";
        if (status !== "opened" && bridge.browse && c.home) bridge.browse(c.home);
        state.woken.push({ kind: "tailscale", status: status, at: Date.now() });
        return ok({ via: "tailscale", status: status, id: c.id });
      }
      if (c.kind === "action") return ok({ via: "action", phrase: state.actionPhrase, id: c.id });
      if (c.kind === "teamlogin") return ok({ via: "teamlogin", id: c.id });
      if (c.home && bridge.browse && !blocked(c.home)) bridge.browse(c.home);
      return ok({ via: "browser", id: c.id });
    }

    function run(id, input, bridge) {
      ensure();
      input = input || {};
      bridge = bridge || {};
      var held;
      if (id === "session-isolate") {
        var sid = "s" + (state.seq++);
        var agent = input.agent || "Eve";
        state.sessions[sid] = { id: sid, agent: agent, files: {}, history: [], held: "" };
        if (!state.agents[agent]) state.agents[agent] = { inbox: [], screen: sid, team: true };
        state.agents[agent].screen = sid;
        state.current = sid;
        return ok({ session: sid });
      }
      if (id === "session-use") {
        if (!state.sessions[input.session]) return fail("missing session");
        state.current = input.session;
        return ok({ session: state.current });
      }
      if (id === "session-files") {
        var fname = safeName(input.name);
        if (!fname) return fail("bad name");
        current().files[fname] = String(input.text == null ? "" : input.text).slice(0, 100000);
        if (bridge.writeFile) bridge.writeFile(fname, current().files[fname]);
        note("wrote " + fname);
        return ok({ name: fname });
      }
      if (id === "session-read") {
        var rname = safeName(input.name);
        if (!rname || current().files[rname] == null) return fail("missing");
        return ok({ text: current().files[rname] });
      }
      if (id === "session-browser" || id === "page-map") {
        held = heldError();
        if (held) return held;
        var url = input.url || (id === "page-map" ? "https://www.openstreetmap.org/search?query=" + encodeURIComponent(input.query || "tablet") : "");
        if (blocked(url)) return fail("blocked");
        note("browse " + url);
        if (bridge.browse) bridge.browse(url);
        return ok({ url: url });
      }
      if (id === "session-terminal" || id === "local-terminal") return terminal(input.line);
      if (id === "local-files") return run("session-files", input, bridge);
      if (id === "network-policy") {
        if (input.block) {
          var host = String(input.block).toLowerCase();
          if (state.policy.block.indexOf(host) < 0) state.policy.block.push(host);
        }
        if (input.allow) {
          var allowHost = String(input.allow).toLowerCase();
          if (state.policy.allow.indexOf(allowHost) < 0) state.policy.allow.push(allowHost);
        }
        if (input.clear) state.policy = { allow: [], block: [] };
        return ok({ policy: state.policy });
      }
      if (id === "ca-cert") {
        var pem = String(input.pem || "");
        if (pem.indexOf("BEGIN CERTIFICATE") < 0) return fail("not a certificate");
        state.certs.push({ at: Date.now(), bytes: pem.length });
        if (bridge.writeFile) bridge.writeFile("ca-" + state.certs.length + ".pem", pem.slice(0, 100000));
        return ok({ installed: false, saved: state.certs.length });
      }
      if (id === "multi-screen") {
        return ok({
          screens: Object.keys(state.agents).map(function (name) {
            return { agent: name, screen: state.agents[name].screen };
          })
        });
      }
      if (id === "takeover-sso" || id === "takeover-passkey" || id === "takeover-captcha" || id === "takeover-qr" || id === "takeover-card") {
        var reason = id.replace("takeover-", "");
        current().held = reason;
        note("takeover " + reason);
        if (reason === "sso" && input.url && !blocked(input.url) && bridge.browse) bridge.browse(input.url);
        if (reason === "passkey" && bridge.vaultPut) {
          bridge.vaultPut("passkey", String(input.value || ""));
          indexVault("passkey", "login", "passkey", "personal");
        }
        if (reason === "captcha" && bridge.vaultPut) {
          bridge.vaultPut("captcha-answer", String(input.answer || ""));
          indexVault("captcha-answer", "human", "captcha", "personal");
        }
        if (reason === "qr") {
          current().files["qr.txt"] = String(input.text || "");
        }
        if (reason === "card") {
          var last4 = String(input.last4 || "").replace(/\D/g, "");
          if (last4.length !== 4) return fail("last 4");
          if (bridge.vaultPut) {
            bridge.vaultPut("card-last4", last4);
            bridge.vaultPut("card-hint", String(input.hint || ""));
          }
          indexVault("card-last4", "card", String(input.hint || "card"), "personal");
        }
        return ok({ held: reason, exposed: false });
      }
      if (id === "takeover-resume") {
        current().held = "";
        note("resume");
        return ok({ held: "" });
      }
      if (id === "agent-handoff") {
        var to = input.to;
        if (!to || !state.agents[to]) return fail("unknown agent");
        state.agents[to].inbox.push({ from: input.from || current().agent, text: String(input.text || ""), at: Date.now() });
        state.messages.push({ kind: "handoff", to: to, text: String(input.text || ""), at: Date.now() });
        return ok({ to: to });
      }
      if (id === "shared-session") {
        var sharedName = safeName(input.name || "shared.txt");
        if (!sharedName) return fail("bad name");
        state.sharedFiles[sharedName] = String(input.text || "");
        return ok({ name: sharedName });
      }
      if (id === "shared-read") {
        var sharedKey = safeName(input.name || "shared.txt");
        if (state.sharedFiles[sharedKey] == null) return fail("missing");
        return ok({ text: state.sharedFiles[sharedKey] });
      }
      if (id === "team-message") {
        var dest = input.to;
        if (!dest || !state.agents[dest]) return fail("unknown agent");
        var msg = { id: "m" + (state.seq++), from: input.from || "Eve", to: dest, text: String(input.text || ""), at: Date.now(), reactions: [] };
        state.messages.push(msg);
        state.agents[dest].inbox.push(msg);
        return ok({ id: msg.id });
      }
      if (id === "team-react") {
        var found = null;
        state.messages.forEach(function (msg) { if (msg.id === input.id) found = msg; });
        if (!found) return fail("missing message");
        found.reactions.push(String(input.reaction || "ack"));
        state.woken.push({ agent: found.to, at: Date.now(), reaction: input.reaction || "ack" });
        return ok({ woken: found.to });
      }
      if (id === "coding-task") {
        var task = { id: "c" + (state.seq++), repo: input.repo || "toniruffin27-wq/Source-Hub", text: String(input.text || ""), at: Date.now() };
        state.coding.push(task);
        var issueRepo = /^toniruffin27-wq\/[A-Za-z0-9._-]+$/.test(task.repo) ? task.repo : "toniruffin27-wq/Source-Hub";
        if (bridge.github) bridge.github("POST", "/repos/" + issueRepo + "/issues", JSON.stringify({ title: "Coding agent: " + task.repo, body: task.text }));
        return ok({ id: task.id });
      }
      if (id === "pr-track") {
        var pr = { number: Number(input.number) || 0, state: String(input.state || "open"), at: Date.now() };
        state.prs.push(pr);
        if (!pr.number && bridge.github) bridge.github("GET", "/repos/toniruffin27-wq/Source-Hub/pulls?state=all&per_page=10", "");
        if (pr.state) fire("github:" + pr.state, bridge);
        return ok({ tracked: state.prs.length });
      }
      if (id === "connector") {
        var c = findConnector(input.id);
        if (!c) return fail("unknown connector");
        if (input.action === "token") {
          if (!bridge.vaultPut) return fail("vault");
          bridge.vaultPut("tok-" + c.id, String(input.token || ""));
          indexVault("tok-" + c.id, "token", c.name, input.scope || "personal");
          state.connectors[c.id] = { connected: true, scope: input.scope || "personal" };
          return ok({ connected: true, exposed: false });
        }
        if (input.action === "send" && (c.kind === "mail")) {
          return guard(bridge, "mail", "Send mail through " + c.name, function () {
            if (bridge.mail) bridge.mail(String(input.to || ""), String(input.subject || c.name), String(input.body || ""));
            var eml = "From: tablet\nTo: " + String(input.to || "") + "\nSubject: " + String(input.subject || "") + "\n\n" + String(input.body || "");
            current().files["out-" + (state.seq++) + ".eml"] = eml.slice(0, 100000);
            return ok({ via: "mail-app" });
          });
        }
        if (input.action === "send" && c.kind === "slack") {
          var slackToken = token(bridge, "slack");
          if (!slackToken) {
            if (bridge.browse) bridge.browse(c.home);
            return ok({ via: "browser" });
          }
          return guard(bridge, "http-post", "Post to Slack", function () {
            if (bridge.http) bridge.http("POST", "https://slack.com/api/chat.postMessage", "Bearer " + slackToken, JSON.stringify({ channel: input.channel || "#general", text: input.text || "" }));
            state.messages.push({ kind: "slack", text: String(input.text || ""), at: Date.now() });
            return ok({ via: "slack-api" });
          });
        }
        if (input.action === "send" && c.kind === "linear") {
          var linearToken = token(bridge, "linear");
          if (!linearToken) {
            if (bridge.browse) bridge.browse(c.home);
            return ok({ via: "browser" });
          }
          return guard(bridge, "http-post", "Create a Linear issue", function () {
            if (bridge.http) bridge.http("POST", "https://api.linear.app/graphql", "Bearer " + linearToken, JSON.stringify({ query: "mutation($t:String!){ issueCreate(input:{title:$t}){ success } }", variables: { t: input.text || "Source Hub" } }));
            return ok({ via: "linear-api" });
          });
        }
        if (input.action === "send" && c.kind === "sentry") {
          var sentryToken = token(bridge, "sentry");
          if (sentryToken && bridge.http) bridge.http("GET", "https://sentry.io/api/0/", "Bearer " + sentryToken, "");
          else if (bridge.browse) bridge.browse(c.home);
          return ok({ via: sentryToken ? "sentry-api" : "browser" });
        }
        if (input.action === "send" && c.kind === "pagerduty") {
          var pd = token(bridge, "pagerduty");
          if (pd && bridge.http) bridge.http("GET", "https://api.pagerduty.com/users/me", "Token token=" + pd, "");
          else if (bridge.browse) bridge.browse(c.home);
          return ok({ via: pd ? "pagerduty-api" : "browser" });
        }
        if (c.kind === "home") {
          state.scenes.push({ name: input.note || "scene", url: input.url || "", at: Date.now() });
          if (input.url) {
            if (blocked(input.url)) return fail("blocked");
            var homeToken = token(bridge, "applehome");
            if (homeToken && bridge.http) return guard(bridge, "http-post", "Call the home bridge", function () {
              bridge.http("POST", input.url, "Bearer " + homeToken, input.body || "{}");
              return ok({ via: "home-bridge" });
            });
            if (bridge.browse) bridge.browse(input.url);
          }
          return ok({ via: "scene" });
        }
        if (c.kind === "mcp" || input.action === "mcp") {
          if (!input.url || blocked(input.url)) return fail("blocked");
          return guard(bridge, "http-post", "Call the MCP server", function () {
            if (bridge.http) bridge.http(input.method || "POST", input.url, input.token ? "Bearer " + input.token : "", input.body || "{}");
            return ok({ via: "mcp" });
          });
        }
        if (c.kind === "x" && input.action === "search") return run("x-search", input, bridge);
        return openConnector(c, bridge);
      }
      if (id === "connectors-open") {
        CONNECTORS.forEach(function (c) { openConnector(c, bridge); });
        return ok({ count: CONNECTORS.length });
      }
      if (id === "dial") {
        var number = digits(input.number);
        if (number.length < 3 || number.length > 16) return fail("bad number");
        if (onDnc(number)) return fail("dnc");
        return guard(bridge, "dial", "Call " + number, function () {
          state.calls.push({ number: number, at: Date.now() });
          if (bridge.dial) bridge.dial(number);
          note("dial " + number);
          return ok({ number: number });
        });
      }
      if (id === "dnc-add") {
        var dnc = digits(input.number);
        if (dnc.length < 3) return fail("bad number");
        if (state.dnc.indexOf(dnc) < 0) state.dnc.push(dnc);
        return ok({ listed: dnc });
      }
      if (id === "voice-note") {
        var said = String(input.text || "").slice(0, 4000);
        if (!said) return fail("empty");
        state.voiceNotes.push({ text: said, at: Date.now() });
        state.agents.Eve.inbox.push({ from: "voice", text: said, at: Date.now() });
        return ok({});
      }
      if (id === "meeting-join") {
        var meet = String(input.url || "");
        var meetHost = hostOf(meet);
        if (!meetHost || blocked(meet)) return fail("meeting link");
        if (meetHost !== "meet.google.com" && meetHost !== "zoom.us" && !meetHost.endsWith(".zoom.us") && meetHost !== "teams.microsoft.com" && !meetHost.endsWith(".teams.microsoft.com")) return fail("meeting link");
        var meeting = { id: "meet" + (state.seq++), url: meet, lines: [], summary: null };
        state.meetings.push(meeting);
        if (bridge.browse) bridge.browse(meet);
        return ok({ id: meeting.id });
      }
      if (id === "meeting-transcript") {
        var active = state.meetings[state.meetings.length - 1];
        if (!active) return fail("no meeting");
        active.lines.push(String(input.text || "").slice(0, 500));
        return ok({ lines: active.lines.length });
      }
      if (id === "meeting-summary") {
        var last = state.meetings[state.meetings.length - 1];
        if (!last) return fail("no meeting");
        var actions = [];
        last.lines.forEach(function (line) {
          if (/^(todo|action|please|follow up|we should)\b/i.test(String(line).trim())) actions.push(String(line).trim());
        });
        last.summary = { lines: last.lines.length, actions: actions, preview: last.lines.slice(0, 3).join(" | ") };
        return ok({ summary: last.summary });
      }
      if (id === "agent-email") {
        var agentName = String(input.agent || "Eve Hub");
        var parts = agentName.toLowerCase().replace(/[^a-z ]/g, " ").split(/\s+/).filter(Boolean);
        if (parts.length < 2) parts.push("hub");
        var n = state.seq % 100;
        state.seq += 1;
        var box = parts[0] + "-" + parts[1] + "-" + (n < 10 ? "0" : "") + n;
        state.mailboxes[box] = { agent: agentName, allow: input.allow || [], at: Date.now() };
        return ok({ mailbox: box });
      }
      if (id === "mail-filter") {
        var from = String(input.from || "");
        var subject = String(input.subject || "");
        var body = String(input.body || "");
        var eml = "From: " + from + "\nSubject: " + subject + "\n\n" + body;
        current().files["in-" + (state.seq++) + ".eml"] = eml.slice(0, 100000);
        state.mailLog.push({ from: from, subject: subject, at: Date.now() });
        var domain = from.split("@")[1] || "";
        var notes = [];
        Object.keys(state.mailboxes).forEach(function (box) {
          var allow = state.mailboxes[box].allow || [];
          var hit = allow.length === 0 || allow.indexOf(from) >= 0 || allow.indexOf(domain) >= 0;
          if (hit) notes = notes.concat(fire("email", bridge));
        });
        if (!Object.keys(state.mailboxes).length) notes = notes.concat(fire("email", bridge));
        return ok({ saved: true, notes: notes });
      }
      if (id === "chat-share") {
        if (bridge.share) bridge.share(String(input.text || ""));
        state.messages.push({ kind: input.channel || "tablet", text: String(input.text || ""), at: Date.now() });
        return ok({ via: "share" });
      }
      if (id === "x-search") {
        var q = String(input.query || input.text || "").trim();
        if (!q) return fail("empty");
        var xurl = "https://x.com/search?q=" + encodeURIComponent(q) + "&src=typed_query&f=live";
        if (bridge.browse) bridge.browse(xurl);
        return ok({ url: xurl });
      }
      if (id === "x-list") {
        var listName = String(input.name || "").trim();
        if (!listName) return fail("name");
        state.lists.push({ name: listName, accounts: input.accounts || [], at: Date.now() });
        return ok({ count: state.lists.length });
      }
      if (id === "point-chat") {
        var point = { note: String(input.note || input.text || ""), url: String(input.url || ""), at: Date.now() };
        if (!point.note) return fail("empty");
        state.points.push(point);
        state.agents.Eve.inbox.push({ from: "point", text: point.note, at: point.at });
        return ok({});
      }
      if (id === "page-save" || id === "page-table" || id === "page-filter") {
        var title = String(input.title || "Page").slice(0, 80);
        var page = {
          title: title,
          body: String(input.body || "").slice(0, 100000),
          rows: input.rows || [],
          at: Date.now()
        };
        state.pages[title] = page;
        if (id === "page-filter") {
          var needle = String(input.filter || "").toLowerCase();
          var lines = page.body.split("\n").filter(function (line) { return !needle || line.toLowerCase().indexOf(needle) >= 0; });
          return ok({ lines: lines });
        }
        return ok({ title: title, rows: page.rows.length });
      }
      if (id === "web-app") {
        var appBody = String(input.body || "");
        if (/<script/i.test(appBody)) return fail("script");
        var appName = String(input.name || "App").slice(0, 40);
        state.apps[appName] = { name: appName, body: appBody.slice(0, 100000), at: Date.now() };
        return ok({ name: appName });
      }
      if (id === "deck") {
        var deckTitle = String(input.title || "Deck").slice(0, 80);
        state.decks[deckTitle] = { title: deckTitle, slides: input.slides || [], at: Date.now() };
        return ok({ slides: (input.slides || []).length });
      }
      if (id === "media-job") {
        var prompt = String(input.prompt || "").trim();
        if (!prompt) return fail("prompt");
        var endpoint = bridge.vaultGet ? bridge.vaultGet("tok-media-url") : "";
        if (endpoint && !blocked(endpoint) && bridge.http) {
          return guard(bridge, "http-post", "Send the media prompt", function () {
            bridge.http("POST", endpoint, "Bearer " + (bridge.vaultGet("tok-media") || ""), JSON.stringify({ prompt: prompt }));
            state.media.push({ prompt: prompt, via: "endpoint", at: Date.now() });
            return ok({ via: "endpoint" });
          });
        }
        state.media.push({ prompt: prompt, via: "queued", at: Date.now() });
        return ok({ via: "queued" });
      }
      if (id === "file-transfer") {
        var tname = safeName(input.name);
        if (!tname || current().files[tname] == null) return fail("missing");
        state.sharedFiles[tname] = current().files[tname];
        state.transfers.push({ name: tname, at: Date.now() });
        if (bridge.writeFile) bridge.writeFile(tname, state.sharedFiles[tname]);
        return ok({ name: tname });
      }
      if (id === "cart-add") {
        var store = String(input.store || "").trim();
        var item = String(input.item || "").trim();
        if (!store || !item) return fail("store and item");
        state.cart.push({ id: "k" + (state.seq++), store: store, item: item });
        return ok({ groups: grouped() });
      }
      if (id === "cart-group") return ok({ groups: grouped() });
      if (id === "cart-remove") {
        state.cart = state.cart.filter(function (item) { return item.id !== input.id && item.item !== input.item; });
        return ok({ groups: grouped() });
      }
      if (id === "cart-clear") {
        state.cart = [];
        return ok({ groups: {} });
      }
      if (id === "cart-checkout") {
        if (!state.cart.length) return fail("empty");
        var curl = String(input.url || "");
        if (blocked(curl)) return fail("blocked");
        return guard(bridge, "checkout", "Check out", function () {
          var card = bridge.vaultGet ? bridge.vaultGet("card-last4") : "";
          state.checkout = { store: state.cart[0].store, url: curl, status: "open", card: card ? "•••• " + card : "no card on file", fraud: "" };
          if (bridge.browse) bridge.browse(curl);
          return ok({ card: state.checkout.card });
        });
      }
      if (id === "cart-cancel") {
        if (state.checkout) state.checkout.status = "cancelled";
        return ok({ status: state.checkout ? state.checkout.status : "none" });
      }
      if (id === "payment-ref") {
        var pan = String(input.last4 || "").replace(/\D/g, "");
        if (pan.length !== 4) return fail("last 4");
        if (bridge.vaultPut) {
          bridge.vaultPut("card-last4", pan);
          bridge.vaultPut("card-hint", String(input.hint || ""));
        }
        indexVault("card-last4", "card", String(input.hint || "card"), "personal");
        return ok({ stored: "last4", exposed: false });
      }
      if (id === "fraud-confirm") {
        if (!state.checkout) return fail("no checkout");
        state.checkout.fraud = "confirmed";
        state.checkout.status = "confirmed";
        return ok({ fraud: "confirmed" });
      }
      if (id === "flight-search") {
        var now = Date.now();
        state.flights = state.flights.filter(function (stamp) { return stamp > now - 86400000; });
        var hour = state.flights.filter(function (stamp) { return stamp > now - 3600000; }).length;
        if (hour >= 60 || state.flights.length >= 200) return fail("rate limit");
        state.flights.push(now);
        var furl = "https://www.google.com/travel/flights?q=" + encodeURIComponent(input.query || "flight");
        if (bridge.browse) bridge.browse(furl);
        return ok({ url: furl });
      }
      if (id === "reservation") {
        var place = String(input.place || "").trim();
        if (!place) return fail("place");
        var res = { place: place, status: input.blocked ? "paused" : "open", reason: input.blocked ? (input.reason || "site blocked") : "", at: Date.now() };
        state.reservations.push(res);
        var rurl = input.url || ("https://www.google.com/search?q=" + encodeURIComponent(place + " reservation"));
        if (!input.blocked && bridge.browse && !blocked(rurl)) bridge.browse(rurl);
        if (bridge.book) bridge.book(place);
        return ok({ status: res.status, reason: res.reason });
      }
      if (id === "skill-teach") {
        var skill = String(input.name || "").trim();
        if (!skill) return fail("name");
        state.skills[skill] = { name: skill, steps: input.steps || [], at: Date.now() };
        return ok({ name: skill, steps: state.skills[skill].steps.length });
      }
      if (id === "skill-run") {
        held = heldError();
        if (held) return held;
        var known = state.skills[input.name];
        if (!known) return fail("missing skill");
        runSteps(known.steps, bridge);
        note("skill " + known.name);
        return ok({ name: known.name });
      }
      if (id === "routine-schedule") {
        var routineName = String(input.name || "").trim();
        if (!routineName || !state.skills[input.skill]) return fail("skill");
        var every = Math.max(60000, Number(input.everyMs) || 3600000);
        state.routines.push({ name: routineName, everyMs: every, nextAt: input.runNow ? 0 : Date.now() + every, skill: input.skill, trigger: String(input.trigger || ""), last: 0 });
        return ok({ name: routineName });
      }
      if (id === "routine-trigger" || id === "fire-trigger") {
        var source = String(input.source || input.trigger || "");
        var notes = fire(source, bridge);
        return ok({ notes: notes });
      }
      if (id === "webhook") {
        var hook = String(input.name || "").trim();
        if (!hook) return fail("name");
        var hookNotes = fire("webhook:" + hook, bridge);
        return ok({ notes: hookNotes });
      }
      if (id === "page-watch") {
        if (!input.url || blocked(input.url)) return fail("blocked");
        state.watches.push({ url: input.url, last: "" });
        return ok({ watched: state.watches.length });
      }
      if (id === "tick") {
        var tickNow = Number(input.now) || Date.now();
        var tickNotes = [];
        state.routines.forEach(function (routine) {
          if (!routine.trigger && routine.nextAt <= tickNow && state.skills[routine.skill]) {
            runSteps(state.skills[routine.skill].steps, bridge);
            routine.last = tickNow;
            routine.nextAt = tickNow + routine.everyMs;
            tickNotes.push(routine.name + " ran");
          }
        });
        state.watches.forEach(function (watch) {
          if (bridge.http && !blocked(watch.url)) {
            watch.last = bridge.http("GET", watch.url, "", "") || "";
          }
        });
        return ok({ notes: tickNotes });
      }
      if (id === "memory-remember") {
        var memoryText = String(input.text || "").trim();
        if (!memoryText) return fail("empty");
        state.memories.push({ text: memoryText, at: Date.now() });
        return ok({ count: state.memories.length });
      }
      if (id === "memory-update") {
        var match = String(input.match || "");
        var changed = false;
        state.memories.forEach(function (m) {
          if (!changed && m.text.indexOf(match) >= 0) {
            m.text = String(input.text || "");
            changed = true;
          }
        });
        if (!changed) return fail("missing");
        return ok({});
      }
      if (id === "memory-forget") {
        if (input.all) state.memories = [];
        else {
          var gone = String(input.match || "");
          state.memories = state.memories.filter(function (m) { return m.text.indexOf(gone) < 0; });
        }
        return ok({ count: state.memories.length });
      }
      if (id === "vault-save" || id === "secure-form") {
        var vkey = String(input.key || "").toLowerCase();
        if (!/^[a-z0-9-]{1,40}$/.test(vkey)) return fail("bad key");
        var scope = input.scope === "team" ? "team" : "personal";
        if (bridge.vaultPut) bridge.vaultPut(vkey, String(input.value || ""));
        indexVault(vkey, input.kind || "secret", String(input.hint || ""), scope);
        return ok({ exposed: false, scope: scope });
      }
      if (id === "vault-read") {
        var want = String(input.key || "");
        var entry = null;
        state.vaultIndex.forEach(function (item) { if (item.key === want) entry = item; });
        if (!entry) return fail("missing");
        if ((input.scope || "personal") === "team" && entry.scope !== "team") return fail("personal vault");
        var secret = bridge.vaultGet ? bridge.vaultGet(want) : "";
        if ((input.scope || "personal") === "team") return ok({ value: secret, scope: "team" });
        return ok({ hint: entry.hint, exposed: false });
      }
      if (id === "onepassword") {
        var itemName = String(input.item || "").trim();
        if (!itemName) return fail("item");
        indexVault("op-" + safeName(itemName).toLowerCase().slice(0, 20), "1password", itemName, "personal");
        if (bridge.browse) bridge.browse("https://my.1password.com");
        return ok({ item: itemName, exposed: false });
      }
      if (id === "approval-always") {
        if (!input.action) return fail("action");
        state.approvals.always[input.action] = true;
        return ok({ action: input.action });
      }
      if (id === "approval-yes") {
        state.approvals.once = true;
        return ok({ once: true });
      }
      if (id === "approval-deny") {
        return ok({ decision: "deny" });
      }
      if (id === "enterprise-rules") {
        var rule = String(input.rule || "").toLowerCase().trim();
        if (!/^((ask|allow|deny) )[a-z0-9-]{2,20}$/.test(rule)) return fail("bad rule");
        state.rules.enterprise.push(rule);
        return ok({ rule: rule });
      }
      if (id === "slack-api") return run("connector", { id: "slack", action: "send", text: input.text || "hello", channel: input.channel || "#general" }, bridge);
      if (id === "linear-api") return run("connector", { id: "linear", action: "send", text: input.text || "Source Hub task" }, bridge);
      if (id === "mcp") return run("connector", { id: "mcp", action: "mcp", url: input.url, token: input.token, body: input.body, method: input.method }, bridge);
      if (id === "location") return openConnector(findConnector("location"), bridge);
      if (id === "alarm") {
        var hour = Number(input.hour);
        var minute = Number(input.minute);
        if (!(hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59)) return fail("time");
        if (bridge.alarm) bridge.alarm(hour, minute, input.label || "Source Hub");
        return ok({ hour: hour, minute: minute });
      }
      if (id === "contact") {
        if (!input.name) return fail("name");
        if (bridge.contact) bridge.contact(String(input.name), digits(input.phone));
        return ok({});
      }
      if (id === "reminder") {
        if (bridge.book) bridge.book(String(input.title || "Reminder"));
        return ok({});
      }
      if (id === "tailscale") return openConnector(findConnector("tailscale"), bridge);
      if (id === "action-button") {
        if (input.phrase) state.actionPhrase = String(input.phrase).slice(0, 240);
        return ok({ phrase: state.actionPhrase });
      }
      if (id === "chat") return routeChat(String(input.text || ""));
      return fail("missing");
    }

    function routeChat(text) {
      var low = text.toLowerCase();
      if (!text.trim()) return { ok: true, consumed: false };
      if (low.indexOf("do not call ") === 0) {
        var added = run("dnc-add", { number: text });
        return { ok: added.ok, consumed: true, say: added.ok ? "That number is on the Do Not Call list." : "Give me the number.", open: "call" };
      }
      if (low.indexOf("call ") === 0) return { ok: true, consumed: true, open: "call", say: "Opening the phone line." };
      if (low.indexOf("meet ") === 0 || low.indexOf("zoom") === 0 || low.indexOf("meeting") === 0) return { ok: true, consumed: true, open: "meeting" };
      if (low.indexOf("cart") === 0 || low.indexOf("checkout") === 0) return { ok: true, consumed: true, open: "cart" };
      if (low.indexOf("flight ") === 0) return { ok: true, consumed: true, open: "cart", say: "Flight search uses the rate limit of 60 an hour and 200 a day." };
      if (low.indexOf("routine") === 0 || low.indexOf("webhook ") === 0) return { ok: true, consumed: true, open: "routines" };
      if (low.indexOf("vault") === 0 || low.indexOf("secure form") === 0) return { ok: true, consumed: true, open: "vault" };
      if (low.indexOf("computer") === 0 || low.indexOf("terminal") === 0 || low.indexOf("files") === 0) return { ok: true, consumed: true, open: "computer" };
      if (low.indexOf("handoff ") === 0 || low.indexOf("hand off") === 0 || low.indexOf("agents") === 0) return { ok: true, consumed: true, open: "agents" };
      if (low.indexOf("connector") === 0 || low.indexOf("connect ") === 0) return { ok: true, consumed: true, open: "connectors" };
      if (low.indexOf("page ") === 0 || low.indexOf("deck ") === 0) return { ok: true, consumed: true, open: "pages" };
      if (low.indexOf("teach ") === 0 || low.indexOf("skill") === 0) return { ok: true, consumed: true, open: "skill" };
      if (low.indexOf("point ") === 0) {
        run("point-chat", { note: text.replace(/^point\s+/i, "") });
        return { ok: true, consumed: true, say: "Point kept with the next task." };
      }
      if (low.indexOf("remember list") === 0) {
        return { ok: true, consumed: true, say: state.memories.map(function (m) { return m.text; }).join("; ") || "Nothing remembered." };
      }
      return { ok: true, consumed: false };
    }

    return {
      run: run,
      snapshot: function () { ensure(); return JSON.parse(JSON.stringify(state)); },
      catalog: CONNECTORS
    };
  }

  function recorder() {
    var rec = { calls: [], vault: {} };
    rec.approve = function (label, fn) { rec.calls.push("approve"); fn(); };
    rec.browse = function (url) { rec.calls.push("browse " + url); };
    rec.dial = function (n) { rec.calls.push("dial " + n); };
    rec.book = function (t) { rec.calls.push("book " + t); };
    rec.mail = function (to) { rec.calls.push("mail " + to); };
    rec.alarm = function (h, m, label) { rec.calls.push("alarm " + label); };
    rec.contact = function (name) { rec.calls.push("contact " + name); };
    rec.share = function () { rec.calls.push("share"); };
    rec.where = function () { return "36.16,-86.78"; };
    rec.tailscale = function () { rec.calls.push("tailscale"); return "opened"; };
    rec.http = function (method, url) { rec.calls.push("http " + method + " " + url); return "{\"ok\":true}"; };
    rec.vaultPut = function (k, v) { rec.vault[k] = v; return "saved"; };
    rec.vaultGet = function (k) { return rec.vault[k] || ""; };
    rec.writeFile = function (n) { rec.calls.push("file " + n); return "saved"; };
    rec.github = function (method, path) { rec.calls.push("github " + method + " " + path); return { ok: true, body: "[]" }; };
    return rec;
  }

  function called(rec, part) {
    var i;
    for (i = 0; i < rec.calls.length; i++) if (rec.calls[i].indexOf(part) >= 0) return true;
    return false;
  }

  function selfCheck() {
    var missing = [];
    function check(name, fn) {
      try {
        if (!fn()) missing.push(name);
      } catch (e) {
        missing.push(name);
      }
    }
    check("session-isolate", function () {
      var app = create(memoryStorage());
      var r = app.run("session-isolate", { agent: "SEVZ" }, recorder());
      return r.ok && app.snapshot().agents.SEVZ.screen === r.session;
    });
    check("session-files", function () {
      var app = create(memoryStorage());
      app.run("session-files", { name: "notes.txt", text: "hello tablet" }, recorder());
      var r = app.run("session-read", { name: "notes.txt" }, recorder());
      return r.ok && r.text === "hello tablet";
    });
    check("session-persist", function () {
      var storage = memoryStorage();
      create(storage).run("session-files", { name: "keep.txt", text: "still-here" }, recorder());
      var r = create(storage).run("session-read", { name: "keep.txt" }, recorder());
      return r.ok && r.text === "still-here";
    });
    check("session-browser", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("session-browser", { url: "https://example.com/a" }, rec);
      return r.ok && called(rec, "browse https://example.com/a");
    });
    check("session-terminal", function () {
      var app = create(memoryStorage());
      app.run("session-terminal", { line: "write plan.txt stay" }, recorder());
      var r = app.run("session-terminal", { line: "cat plan.txt" }, recorder());
      return r.ok && r.text === "stay";
    });
    check("local-terminal", function () {
      var r = create(memoryStorage()).run("local-terminal", { line: "pwd" }, recorder());
      return r.ok && r.text.indexOf("tablet://sessions/") === 0;
    });
    check("local-files", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("local-files", { name: "local.txt", text: "on tablet" }, rec);
      return r.ok && called(rec, "file local.txt");
    });
    check("network-policy", function () {
      var app = create(memoryStorage());
      app.run("network-policy", { block: "example.com" }, recorder());
      var r = app.run("session-browser", { url: "https://example.com/secret" }, recorder());
      return r.ok === false && r.error === "blocked";
    });
    check("ca-cert", function () {
      var r = create(memoryStorage()).run("ca-cert", { pem: "-----BEGIN CERTIFICATE-----\nMIIB\n-----END CERTIFICATE-----" }, recorder());
      return r.ok && r.installed === false && r.saved === 1;
    });
    check("multi-screen", function () {
      var r = create(memoryStorage()).run("multi-screen", {}, recorder());
      return r.ok && r.screens.length >= 5;
    });
    check("takeover-sso", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("takeover-sso", { url: "https://accounts.google.com" }, rec);
      var blocked = app.run("session-terminal", { line: "ls" }, rec);
      return r.ok && r.exposed === false && blocked.error === "held" && called(rec, "accounts.google.com");
    });
    check("takeover-passkey", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var secret = "pass-value-should-not-leak";
      var r = app.run("takeover-passkey", { value: secret }, rec);
      return r.ok && r.exposed === false && rec.vault.passkey === secret && JSON.stringify(app.snapshot()).indexOf(secret) < 0;
    });
    check("takeover-captcha", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("takeover-captcha", { answer: "human-solved" }, rec);
      return r.ok && r.exposed === false && rec.vault["captcha-answer"] === "human-solved" && JSON.stringify(r).indexOf("human-solved") < 0;
    });
    check("takeover-qr", function () {
      var app = create(memoryStorage());
      app.run("takeover-qr", { text: "qr-code-1" }, recorder());
      return app.run("session-read", { name: "qr.txt" }, recorder()).text === "qr-code-1";
    });
    check("takeover-card", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("takeover-card", { last4: "4242", hint: "work", pan: "4242424242424242" }, rec);
      return r.ok && rec.vault["card-last4"] === "4242" && JSON.stringify(app.snapshot()).indexOf("4242424242424242") < 0;
    });
    check("takeover-resume", function () {
      var app = create(memoryStorage());
      app.run("takeover-sso", { url: "https://accounts.google.com" }, recorder());
      app.run("takeover-resume", {}, recorder());
      return app.run("session-terminal", { line: "echo back" }, recorder()).text === "back";
    });
    check("agent-handoff", function () {
      var app = create(memoryStorage());
      var r = app.run("agent-handoff", { from: "Eve", to: "SEVZ", text: "ship the fix" }, recorder());
      return r.ok && app.snapshot().agents.SEVZ.inbox[0].text === "ship the fix";
    });
    check("shared-session", function () {
      var app = create(memoryStorage());
      app.run("shared-session", { name: "login.txt", text: "signed-in" }, recorder());
      app.run("session-isolate", { agent: "Source Music" }, recorder());
      return app.run("shared-read", { name: "login.txt" }, recorder()).text === "signed-in";
    });
    check("team-message", function () {
      var app = create(memoryStorage());
      var r = app.run("team-message", { from: "Eve", to: "SourceBots", text: "wake up" }, recorder());
      return r.ok && app.snapshot().agents.SourceBots.inbox.length === 1;
    });
    check("team-react", function () {
      var app = create(memoryStorage());
      var msg = app.run("team-message", { to: "SEVZ", text: "look" }, recorder());
      var r = app.run("team-react", { id: msg.id, reaction: "ack" }, recorder());
      return r.ok && r.woken === "SEVZ";
    });
    check("coding-task", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("coding-task", { text: "track the pull request" }, rec);
      return r.ok && called(rec, "github POST");
    });
    check("pr-track", function () {
      var app = create(memoryStorage());
      var r = app.run("pr-track", { number: 12, state: "merged" }, recorder());
      return r.ok && app.snapshot().prs[0].state === "merged";
    });
    check("connectors", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("connectors-open", {}, rec);
      if (!r.ok || r.count !== CONNECTORS.length) return false;
      var homes = ["mail.google.com", "calendar.google.com", "drive.google.com", "docs.google.com", "slack.com", "linear.app", "github.com", "sentry.io", "pagerduty.com", "salesforce.com", "notion.so", "x.com", "tailscale.com"];
      var i;
      for (i = 0; i < homes.length; i++) if (!called(rec, homes[i]) && homes[i] !== "tailscale.com") return false;
      return called(rec, "book ") && called(rec, "tailscale") && called(rec, "alarm ");
    });
    check("dial", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("dial", { number: "+1 (555) 000-1111" }, rec);
      return r.ok && called(rec, "dial +15550001111");
    });
    check("dnc", function () {
      var app = create(memoryStorage());
      app.run("dnc-add", { number: "+15551212" }, recorder());
      var r = app.run("dial", { number: "5551212" }, recorder());
      return r.ok === false && r.error === "dnc";
    });
    check("voice-note", function () {
      var app = create(memoryStorage());
      var r = app.run("voice-note", { text: "book the room" }, recorder());
      return r.ok && app.snapshot().agents.Eve.inbox[0].text === "book the room";
    });
    check("meeting-join", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("meeting-join", { url: "https://meet.google.com/abc-defg-hij" }, rec);
      var bad = create(memoryStorage()).run("meeting-join", { url: "https://example.com/meet" }, recorder());
      return r.ok && called(rec, "meet.google.com") && bad.ok === false;
    });
    check("meeting-transcript", function () {
      var app = create(memoryStorage());
      app.run("meeting-join", { url: "https://zoom.us/j/123" }, recorder());
      return app.run("meeting-transcript", { text: "we should ship" }, recorder()).lines === 1;
    });
    check("meeting-summary", function () {
      var app = create(memoryStorage());
      app.run("meeting-join", { url: "https://teams.microsoft.com/l/meetup-join/1" }, recorder());
      app.run("meeting-transcript", { text: "hello" }, recorder());
      app.run("meeting-transcript", { text: "todo send the notes" }, recorder());
      var r = app.run("meeting-summary", {}, recorder());
      return r.ok && r.summary.actions.length === 1;
    });
    check("agent-email", function () {
      var r = create(memoryStorage()).run("agent-email", { agent: "Eve Hub", allow: ["toniruffin.test"] }, recorder());
      return r.ok && /^[a-z]+-[a-z]+-\d\d$/.test(r.mailbox);
    });
    check("mail-filter", function () {
      var app = create(memoryStorage());
      app.run("agent-email", { agent: "Eve Hub", allow: ["example.com"] }, recorder());
      app.run("skill-teach", { name: "on-mail", steps: [{ op: "remember", text: "mail hit" }] }, recorder());
      app.run("routine-schedule", { name: "inbox", skill: "on-mail", trigger: "email", everyMs: 60000 }, recorder());
      var r = app.run("mail-filter", { from: "a@example.com", subject: "Hi", body: "There" }, recorder());
      var eml = false;
      Object.keys(app.snapshot().sessions.s0.files).forEach(function (name) { if (name.indexOf(".eml") > 0) eml = true; });
      return r.ok && eml && app.snapshot().memories[0].text === "mail hit";
    });
    check("chat-share", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("chat-share", { channel: "imessage", text: "on my way" }, rec);
      return r.ok && called(rec, "share");
    });
    check("x-search", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("x-search", { query: "live spaces" }, rec);
      return r.ok && called(rec, "x.com/search");
    });
    check("x-list", function () {
      var app = create(memoryStorage());
      return app.run("x-list", { name: "Creators", accounts: ["source"] }, recorder()).count === 1;
    });
    check("point-chat", function () {
      var app = create(memoryStorage());
      var r = app.run("point-chat", { note: "this chart", url: "https://example.com/chart" }, recorder());
      return r.ok && app.snapshot().points[0].note === "this chart";
    });
    check("page-save", function () {
      return create(memoryStorage()).run("page-save", { title: "Daily", body: "Ready" }, recorder()).title === "Daily";
    });
    check("page-table", function () {
      var r = create(memoryStorage()).run("page-table", { title: "Stores", rows: [["Ada", "2"], ["Bea", "1"]] }, recorder());
      return r.ok && r.rows === 2;
    });
    check("page-filter", function () {
      var r = create(memoryStorage()).run("page-filter", { title: "Log", body: "alpha\nbeta\nalpha two", filter: "alpha" }, recorder());
      return r.ok && r.lines.length === 2;
    });
    check("page-map", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("page-map", { query: "Nashville" }, rec);
      return r.ok && called(rec, "openstreetmap.org");
    });
    check("web-app", function () {
      var app = create(memoryStorage());
      var bad = app.run("web-app", { name: "Bad", body: "<script>alert(1)</script>" }, recorder());
      var good = app.run("web-app", { name: "Notes", body: "A plain app" }, recorder());
      return bad.ok === false && good.ok;
    });
    check("deck", function () {
      return create(memoryStorage()).run("deck", { title: "Launch", slides: ["One", "Two"] }, recorder()).slides === 2;
    });
    check("media-job", function () {
      var r = create(memoryStorage()).run("media-job", { prompt: "gold ring" }, recorder());
      return r.ok && r.via === "queued";
    });
    check("file-transfer", function () {
      var app = create(memoryStorage());
      app.run("session-files", { name: "clip.txt", text: "copy me" }, recorder());
      var r = app.run("file-transfer", { name: "clip.txt" }, recorder());
      return r.ok && app.snapshot().sharedFiles["clip.txt"] === "copy me";
    });
    check("cart-add", function () {
      return create(memoryStorage()).run("cart-add", { store: "Ada", item: "Pencil" }, recorder()).ok;
    });
    check("cart-group", function () {
      var app = create(memoryStorage());
      app.run("cart-add", { store: "Ada", item: "Pencil" }, recorder());
      app.run("cart-add", { store: "Bea", item: "Book" }, recorder());
      var g = app.run("cart-group", {}, recorder()).groups;
      return g.Ada.length === 1 && g.Bea.length === 1;
    });
    check("cart-remove", function () {
      var app = create(memoryStorage());
      app.run("cart-add", { store: "Ada", item: "Pencil" }, recorder());
      app.run("cart-remove", { item: "Pencil" }, recorder());
      return app.snapshot().cart.length === 0;
    });
    check("cart-clear", function () {
      var app = create(memoryStorage());
      app.run("cart-add", { store: "Ada", item: "Pencil" }, recorder());
      app.run("cart-clear", {}, recorder());
      return app.snapshot().cart.length === 0;
    });
    check("cart-checkout", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      app.run("cart-add", { store: "Ada", item: "Pencil" }, rec);
      var r = app.run("cart-checkout", { url: "https://example.com/checkout" }, rec);
      return r.ok && r.card && called(rec, "example.com/checkout");
    });
    check("cart-cancel", function () {
      var app = create(memoryStorage());
      app.run("cart-add", { store: "Ada", item: "Pencil" }, recorder());
      app.run("cart-checkout", { url: "https://example.com/checkout" }, recorder());
      return app.run("cart-cancel", {}, recorder()).status === "cancelled";
    });
    check("payment-ref", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("payment-ref", { last4: "4242", hint: "work", pan: "4242424242424242" }, rec);
      return r.ok && r.exposed === false && rec.vault["card-last4"] === "4242" && JSON.stringify(app.snapshot()).indexOf("4242424242424242") < 0;
    });
    check("fraud-confirm", function () {
      var app = create(memoryStorage());
      app.run("cart-add", { store: "Ada", item: "Pencil" }, recorder());
      app.run("cart-checkout", { url: "https://example.com/checkout" }, recorder());
      return app.run("fraud-confirm", {}, recorder()).fraud === "confirmed";
    });
    check("flight-search", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("flight-search", { query: "BNA to SFO" }, rec);
      return r.ok && called(rec, "google.com/travel/flights");
    });
    check("flight-limit", function () {
      var app = create(memoryStorage());
      var i;
      for (i = 0; i < 70; i++) {
        var r = app.run("flight-search", { query: "test" }, recorder());
        if (!r.ok) return r.error === "rate limit" && i >= 60;
      }
      return false;
    });
    check("reservation", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var open = app.run("reservation", { place: "Ada's" }, rec);
      var paused = app.run("reservation", { place: "Bea", blocked: true, reason: "site blocked" }, rec);
      return open.status === "open" && paused.status === "paused" && paused.reason === "site blocked" && called(rec, "book ");
    });
    check("skill-teach", function () {
      var r = create(memoryStorage()).run("skill-teach", { name: "tidy", steps: [{ op: "remember", text: "tidy" }] }, recorder());
      return r.ok && r.steps === 1;
    });
    check("skill-run", function () {
      var app = create(memoryStorage());
      app.run("skill-teach", { name: "tidy", steps: [{ op: "remember", text: "tidy done" }] }, recorder());
      app.run("skill-run", { name: "tidy" }, recorder());
      return app.snapshot().memories[0].text === "tidy done";
    });
    check("routine-schedule", function () {
      var app = create(memoryStorage());
      app.run("skill-teach", { name: "pulse", steps: [{ op: "remember", text: "tick ran" }] }, recorder());
      app.run("routine-schedule", { name: "Pulse", skill: "pulse", runNow: true }, recorder());
      var r = app.run("tick", { now: Date.now() }, recorder());
      return r.notes.length === 1 && app.snapshot().memories[0].text === "tick ran";
    });
    check("routine-trigger", function () {
      var app = create(memoryStorage());
      app.run("skill-teach", { name: "on-merge", steps: [{ op: "remember", text: "pr merged" }] }, recorder());
      app.run("routine-schedule", { name: "Merge", skill: "on-merge", trigger: "github:merged" }, recorder());
      app.run("fire-trigger", { source: "github:merged" }, recorder());
      return app.snapshot().memories[0].text === "pr merged";
    });
    check("memory-remember", function () {
      return create(memoryStorage()).run("memory-remember", { text: "tea at four" }, recorder()).count === 1;
    });
    check("memory-update", function () {
      var app = create(memoryStorage());
      app.run("memory-remember", { text: "tea at four" }, recorder());
      app.run("memory-update", { match: "tea", text: "tea at five" }, recorder());
      return app.snapshot().memories[0].text === "tea at five";
    });
    check("memory-forget", function () {
      var app = create(memoryStorage());
      app.run("memory-remember", { text: "tea at four" }, recorder());
      app.run("memory-forget", { all: true }, recorder());
      return app.snapshot().memories.length === 0;
    });
    check("vault-save", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("vault-save", { key: "login-ada", value: "secret-login", hint: "Ada", scope: "personal" }, rec);
      return r.ok && r.exposed === false && rec.vault["login-ada"] === "secret-login" && JSON.stringify(app.snapshot()).indexOf("secret-login") < 0;
    });
    check("vault-hint", function () {
      var app = create(memoryStorage());
      app.run("vault-save", { key: "login-ada", value: "secret-login", hint: "Ada desk" }, recorder());
      var r = app.run("vault-read", { key: "login-ada" }, recorder());
      return r.ok && r.hint === "Ada desk" && !r.value;
    });
    check("vault-scope", function () {
      var app = create(memoryStorage());
      app.run("vault-save", { key: "login-ada", value: "hidden-personal", scope: "personal" }, recorder());
      var r = app.run("vault-read", { key: "login-ada", scope: "team" }, recorder());
      return r.ok === false && r.error === "personal vault";
    });
    check("secure-form", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      var r = app.run("secure-form", { key: "api-key", value: "sk-live-hidden", hint: "api" }, rec);
      return r.exposed === false && rec.vault["api-key"] === "sk-live-hidden" && JSON.stringify(r).indexOf("sk-live-hidden") < 0;
    });
    check("onepassword", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("onepassword", { item: "Work mail" }, rec);
      return r.ok && r.exposed === false && called(rec, "my.1password.com");
    });
    check("approval-once", function () {
      var rec = recorder();
      var seen = false;
      rec.dial = function (n) { seen = n; rec.calls.push("dial " + n); };
      var r = create(memoryStorage()).run("dial", { number: "+15550001111" }, rec);
      return r.ok && seen === "+15550001111" && called(rec, "approve");
    });
    check("approval-always", function () {
      var app = create(memoryStorage());
      app.run("approval-always", { action: "dial" }, recorder());
      var rec = recorder();
      rec.approve = function () { throw new Error("should not ask"); };
      var r = app.run("dial", { number: "+15550001111" }, rec);
      return r.ok && !called(rec, "approve");
    });
    check("approval-deny", function () {
      var app = create(memoryStorage());
      app.run("enterprise-rules", { rule: "deny dial" }, recorder());
      var r = app.run("dial", { number: "+15550001111" }, recorder());
      return r.ok === false && r.error === "denied by rule";
    });
    check("approval-yes", function () {
      var app = create(memoryStorage());
      app.run("approval-yes", {}, recorder());
      var bare = recorder();
      bare.approve = null;
      var first = app.run("dial", { number: "+15550001111" }, bare);
      var second = app.run("dial", { number: "+15550002222" }, bare);
      return first.ok === true && second.error === "needs approval";
    });
    check("auto-review", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      rec.approve = function () { rec.calls.push("approve"); };
      app.run("cart-add", { store: "Ada", item: "Pencil" }, rec);
      var r = app.run("cart-checkout", { url: "https://example.com/checkout" }, rec);
      return r.pending === true && called(rec, "approve");
    });
    check("enterprise-rules", function () {
      var r = create(memoryStorage()).run("enterprise-rules", { rule: "ask checkout" }, recorder());
      return r.ok && r.rule === "ask checkout";
    });
    check("tailscale", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("tailscale", {}, rec);
      return r.ok && r.status === "opened";
    });
    check("location", function () {
      var r = create(memoryStorage()).run("location", {}, recorder());
      return r.ok && r.where === "36.16,-86.78";
    });
    check("alarm", function () {
      var rec = recorder();
      var r = create(memoryStorage()).run("alarm", { hour: 7, minute: 30, label: "Standup" }, rec);
      return r.ok && called(rec, "alarm Standup");
    });
    check("contact", function () {
      var rec = recorder();
      return create(memoryStorage()).run("contact", { name: "Ada", phone: "5551212" }, rec).ok && called(rec, "contact Ada");
    });
    check("reminder", function () {
      var rec = recorder();
      return create(memoryStorage()).run("reminder", { title: "Pick up" }, rec).ok && called(rec, "book Pick up");
    });
    check("action-button", function () {
      var app = create(memoryStorage());
      var r = app.run("action-button", { phrase: "show the cart" }, recorder());
      return r.phrase === "show the cart";
    });
    check("mcp", function () {
      var rec = recorder();
      rec.vaultPut("unused", "x");
      var r = create(memoryStorage()).run("mcp", { url: "https://mcp.example.com/rpc", token: "tok", body: "{}" }, rec);
      return r.ok && called(rec, "http POST https://mcp.example.com/rpc");
    });
    check("slack-api", function () {
      var rec = recorder();
      rec.vaultPut("tok-slack", "xoxb-test");
      var r = create(memoryStorage()).run("slack-api", { text: "shipped", channel: "#hub" }, rec);
      return r.ok && r.via === "slack-api" && called(rec, "slack.com/api/chat.postMessage");
    });
    check("linear-api", function () {
      var rec = recorder();
      rec.vaultPut("tok-linear", "lin_test");
      var r = create(memoryStorage()).run("linear-api", { text: "Fix the build" }, rec);
      return r.ok && called(rec, "api.linear.app/graphql");
    });
    check("webhook", function () {
      var app = create(memoryStorage());
      app.run("skill-teach", { name: "on-hook", steps: [{ op: "remember", text: "hook ran" }] }, recorder());
      app.run("routine-schedule", { name: "Hook", skill: "on-hook", trigger: "webhook:build" }, recorder());
      app.run("webhook", { name: "build" }, recorder());
      return app.snapshot().memories[0].text === "hook ran";
    });
    check("page-watch", function () {
      var app = create(memoryStorage());
      var rec = recorder();
      app.run("page-watch", { url: "https://example.com/status" }, rec);
      app.run("tick", { now: Date.now() }, rec);
      return called(rec, "http GET https://example.com/status");
    });
    check("sudo-blocked", function () {
      var r = create(memoryStorage()).run("session-terminal", { line: "sudo ls" }, recorder());
      return r.ok === false && /sudo/.test(r.error);
    });
    check("private-network-blocked", function () {
      var r = create(memoryStorage()).run("mcp", { url: "https://127.0.0.1/latest", token: "t" }, recorder());
      var meta = create(memoryStorage()).run("session-browser", { url: "http://169.254.169.254/" }, recorder());
      return r.ok === false && meta.ok === false;
    });
    check("chat-routes", function () {
      var r = create(memoryStorage()).run("chat", { text: "do not call +15551212" }, recorder());
      return r.consumed === true && r.open === "call";
    });
    return { ok: missing.length === 0, missing: missing, count: 86 };
  }

  root.SourcePlatform = {
    create: create,
    selfCheck: selfCheck,
    catalog: CONNECTORS,
    memoryStorage: memoryStorage
  };
})(typeof globalThis !== "undefined" ? globalThis : this);
