/* DartPanel Remote: every server on one phone, and what DartPanel may do on each. No library, nothing loaded from elsewhere. */
(function () {
  'use strict';
  var api = window.RemoteAPI, S, screen = 'servers', tab = 'access', open = 0, find = '', only = '', picking = false, picked = [], kinds = 'changes', tick = 0, linkT = 0, locked = false;
  var embed = window.parent !== window;
  if (embed) document.body.classList.add('embed');
  var app = document.getElementById('app'), gate = document.getElementById('gate'), sheet = document.getElementById('sheet'), toastEl = document.getElementById('toast');
  var I = {
    server: 'M4 5h16v6H4zM4 13h16v6H4zM7.5 8h.01M7.5 16h.01', dial: 'M12 3v9M6.3 6.3a8 8 0 1 0 11.4 0', eye: 'M2 12s3.6-6.5 10-6.5S22 12 22 12s-3.6 6.5-10 6.5S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z',
    cut: 'M9 7V3M15 7V3M7 7h10v4a5 5 0 0 1-10 0zM12 16v5', list: 'M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01', port: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18',
    shield: 'M12 3l8 3v6c0 5-3.4 8-8 9-4.600-1-8-4-8-9V6z', clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3.500 2', x: 'M6 6l12 12M18 6L6 18', check: 'M5 12.500l4.500 4.500L19 7.500', lock: 'M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 0 1 7 0v3', phone: 'M7 3h10v18H7zM11 18h2', key: 'M8 11a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM11 12l8-8M16 7l3 3', pin: 'M12 21s-7-6-7-11a7 7 0 0 1 14 0c0 5-7 11-7 11zM12 7.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5z', log: 'M6 3h9l4 4v14H6zM9 12h7M9 16h5', plus: 'M12 5v14M5 12h14', find: 'M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM16.200 16.200L20.500 20.500', gear: 'M4 7h9M17 7h3M4 17h3M11 17h9M15 4.800v4.400M9 14.800v4.400', prev: 'M15 5l-7 7 7 7', save: 'M12 4v11M7.500 11l4.500 4.500 4.500-4.500M5 20h14', code: 'M9 7l-5 5 5 5M15 7l5 5-5 5', bin: 'M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13', finger: 'M6 9a6.500 6.500 0 0 1 12 3c0 3-.4 5-1 7M5.500 13c0 2-.2 3.500-.8 5M9 12a3 3 0 0 1 6 0c0 3.500-.5 6-1.500 8M12 12c0 3.500-.6 6-2 8.500', book: 'M5 4h11a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3zM5 17a3 3 0 0 1 3-3h11M9 8h6', exit: 'M14 4h5v16h-5M10 8l-4 4 4 4M6 12h9'
  };
  var MODES = ['full', 'monitor', 'off'], SHORT = { full: 'Full', monitor: 'Monitor', off: 'Off' }, GLYPH = { full: 'dial', monitor: 'eye', off: 'cut' };
  var NAME = { full: 'Full access', monitor: 'Monitoring only', off: 'Disconnected' };
  var SAY = { full: 'DartPanel can manage this server. Changes need your approval in the console.', monitor: 'Readings are sent. No command is accepted.', off: 'No connection to DartPanel. Websites and mail keep running.', wait: 'The agent is connecting to DartPanel.' };
  var MEANS = {
    full: [['on', 'Commands, terminal, files and databases'], ['on', 'Backups and agent updates'], ['on', 'Readings and alerts']],
    monitor: [['no', 'Commands, terminal, files and databases'], ['no', 'Backups and agent updates'], ['on', 'Readings and alerts'], ['on', 'Websites, mail and certificate renewals']],
    off: [['no', 'Everything DartPanel does here'], ['no', 'Readings and alerts'], ['on', 'Websites, mail and certificate renewals']]
  };

  function h(tag, o) {
    var e = document.createElement(tag), k, i;
    for (k in o || {}) {
      if (k === 'on') for (i in o.on) e.addEventListener(i, o.on[i]);
      else if (k === 'text') e.textContent = o.text; else if (o[k] === true) e.setAttribute(k, ''); else if (o[k] !== false && o[k] != null) e.setAttribute(k, o[k]);
    }
    for (i = 2; i < arguments.length; i++) if (arguments[i] != null) [].concat(arguments[i]).forEach(function (c) { if (c != null) e.append(c); });
    return e;
  }
  function svg(tag, o) { var e = document.createElementNS('http://www.w3.org/2000/svg', tag), k; for (k in o) e.setAttribute(k, o[k]); for (k = 2; k < arguments.length; k++) e.append(arguments[k]); return e; }
  function ico(n) { return svg('svg', { viewBox: '0 0 24 24', class: 'ic', 'aria-hidden': 'true' }, svg('path', { d: I[n] })); }
  function $(s, r) { return (r || app).querySelector(s); }
  function toast(t) { toastEl.textContent = t; toastEl.className = 'show'; clearTimeout(toast.t); toast.t = setTimeout(function () { toastEl.className = ''; }, 2600); }
  function cur() { return S.servers.filter(function (s) { return s.id === open; })[0]; }
  function names(ids) { return S.servers.filter(function (s) { return ids.indexOf(s.id) >= 0; }); }
  /* One path for one server and for many: each answers for itself, and those that did not stay chosen. */
  function act(ids, a, done) {
    return api.act(ids, a).then(function (failed) {
      var n = ids.length, f = failed.length;
      if (f) toast(n === 1 ? (api.demo ? names(ids)[0].label + ' did not answer. Nothing changed.' : names(ids)[0].label + ': ' + names(ids)[0].error) : (n - f) + ' of ' + n + ' changed, ' + f + (api.demo ? ' did not answer' : ' did not'));
      else if (done) toast(n === 1 ? done : done + ' on ' + n + ' servers');
      if (picking) { picked = failed; if (!f) picking = false; servers(); }
    }, function (e) { toast(typeof e === 'string' ? e : 'Something went wrong. Try again.'); });
  }
  function ago(t) { var m = Math.round((Date.now() - t) / 6e4); return m < 1 ? 'now' : m < 60 ? m + ' min' : m < 1440 ? Math.round(m / 60) + ' h' : Math.round(m / 1440) + ' d'; }
  function left(ms) { var s = Math.max(0, Math.round(ms / 1e3)), d = Math.floor(s / 86400), H = Math.floor(s % 86400 / 3600), m = Math.floor(s % 3600 / 60); function p(n) { return (n < 10 ? '0' : '') + n; } return d ? d + 'd ' + p(H) + ':' + p(m) : H + ':' + p(m) + ':' + p(s % 60); }

  /* ---- the sheet: every change says what it does, then waits for a held button ---- */
  function hold(label, cls, go) {
    var b = h('button', { type: 'button', class: 'hold ' + (cls || '') }, h('i'), h('span', { text: label })), t = 0;
    function end() { clearTimeout(t); b.classList.remove('press'); }
    b.addEventListener('pointerdown', function (e) { if (e.button || b.disabled) return; b.classList.add('press'); t = setTimeout(function () { end(); if (navigator.vibrate) navigator.vibrate(18); go(); }, 750); });
    ['pointerup', 'pointerleave', 'pointercancel'].forEach(function (n) { b.addEventListener(n, end); });
    b.addEventListener('contextmenu', function (e) { e.preventDefault(); });
    b.addEventListener('click', function (e) { if (e.detail === 0) go(); }); /* keyboard and screen readers */
    return b;
  }
  /* Opening access asks for the phone's own lock again. */
  function verify() {
    var f = h('div', { class: 'scan', role: 'status' }, h('span', null, ico('finger')), h('b', { text: 'Confirm it is you' }), h('small', { text: api.demo ? 'Demonstration: confirmed by itself.' : 'Fingerprint, face or passcode' }));
    sheet.replaceChildren(h('div', { class: 'grab' }), f);
    if (!api.demo) return api.verify().then(function () { f.classList.add('ok'); });
    return new Promise(function (ok) { setTimeout(function () { f.classList.add('ok'); setTimeout(ok, 380); }, 850); });
  }
  function show(title, body, foot) {
    if (locked) return;
    sheet.replaceChildren.apply(sheet, [h('div', { class: 'grab' }), h('h2', { id: 'sheetTitle', tabindex: '-1', autofocus: true, text: title }), h('div', { class: 'sb' }, body)].concat(foot || [], h('button', { type: 'button', class: 'plain', text: 'Cancel', on: { click: function () { sheet.close(); } } })));
    if (!sheet.open) sheet.showModal(); sheet.scrollTop = 0;
  }
  function openSheet(o) {
    var body = [], b, span = o.span || 0;
    if (o.who && o.who.length > 1) body.push(h('div', { class: 'who' }, o.who.map(function (s) { return h('span', { text: s.label }); })));
    if (o.text) body.push(h('p', { class: 'lead', text: o.text }));
    if (o.means) body.push(h('ul', { class: 'means' }, o.means.map(function (m) { return h('li', { class: m[0] }, ico(m[0] === 'on' ? 'check' : 'x'), h('span', { text: m[1] }), h('em', { text: m[0] === 'on' ? 'Works' : 'Stops' })); })));
    if (o.spans) {
      var c = [['No end', 0]].concat(SPANS.slice(0, 3)).map(function (s, i) { return h('button', { type: 'button', class: 'chip', 'aria-pressed': String(s[1] === span), text: s[0], on: { click: function () { span = s[1]; c.forEach(function (x, j) { x.setAttribute('aria-pressed', String(i === j)); }); } } }); });
      body.push(h('div', { class: 'howlong' }, h('small', { text: 'How long?' }), h('div', { class: 'chips' }, c)));
    }
    b = hold('Hold to ' + o.verb, o.danger ? 'danger' : '', function () { b.disabled = true; (o.verify ? verify() : Promise.resolve()).then(function () { sheet.close(); o.go(SPANS.filter(function (s) { return s[1] === span; })[0]); }, function (e) { sheet.close(); toast(e); }); });
    show(o.title, body, b);
  }
  sheet.addEventListener('click', function (e) { if (e.target === sheet) sheet.close(); });
  sheet.addEventListener('close', function () { sheet.replaceChildren(); if (S && cur()) place(MODES.indexOf(cur().mode)); });

  function choose(ids, m) {
    var who = names(ids), n = who.length, on = n > 1 ? n + ' servers' : who[0].label;
    openSheet({ title: { full: 'Allow full access to ' + on + '?', monitor: 'Only monitor ' + on + '?', off: 'Disconnect ' + on + '?' }[m], who: who, means: MEANS[m], spans: m === 'full' && who.some(function (s) { return s.mode !== 'full' || s.back; }), verify: m === 'full', danger: m === 'off',
      verb: { full: 'allow', monitor: 'switch', off: 'disconnect' }[m], go: function (s) { return act(ids, s && m === 'full' ? { ms: s[1], label: s[0] } : { mode: m }, NAME[m]); } });
  }

  /* ---- all servers ---- */
  /* The same cable as on the server's page, drawn small: two lanes, one lane, or cut. */
  function wire(m) {
    return svg('svg', { viewBox: '0 0 40 40', class: 'mini ' + m, 'aria-hidden': 'true' }, m === 'off' ? svg('path', { class: 'loose', d: 'M3 20h9M28 20h9M12 14v12M28 14v12' })
      : svg('g', {}, svg('path', { class: 'base', d: 'M4 14h32M4 26h32' }), svg('path', { class: 'flow a', d: 'M36 14H4' }), svg('path', { class: 'flow b', d: 'M4 26h32' })));
  }
  function word(s) { return s.busy || s.error || (s.back ? 'Full, ' + left(s.until - Date.now()) + ' left' : NAME[s.mode]); }
  function shown() {
    var q = find.trim().toLowerCase();
    return S.servers.filter(function (s) { return (!only || s.mode === only) && (!q || s.ip.toLowerCase().indexOf(q) >= 0 || s.label.toLowerCase().indexOf(q) >= 0); });
  }
  function pick(id) { var i = picked.indexOf(id); if (i < 0) picked.push(id); else picked.splice(i, 1); servers(); }
  function item(s) {
    var on = picked.indexOf(s.id) >= 0, press = 0, held = false;
    var b = h('button', { type: 'button', class: 'srv', 'aria-pressed': picking ? String(on) : null, on: {
      pointerdown: function () { held = false; press = setTimeout(function () { held = true; if (!picking) { picking = true; picked = []; if (navigator.vibrate) navigator.vibrate(18); pick(s.id); } }, 520); },
      click: function () { clearTimeout(press); if (held) return; if (picking) pick(s.id); else enter(s.id); }, contextmenu: function (e) { e.preventDefault(); } } },
      picking ? h('span', { class: 'pick' }, ico('check')) : wire(s.mode), h('span', { class: 'rt' }, h('b', { text: s.label }), h('span', { class: 'ip4', text: s.ip }), h('small', { class: s.error ? 'err' : s.busy ? 'busy' : s.back ? 'soon' : '', 'data-t': s.back && !s.busy && !s.error ? s.id : null, text: word(s) })));
    ['pointerup', 'pointerleave', 'pointercancel'].forEach(function (n) { b.addEventListener(n, function () { clearTimeout(press); }); });
    return h('li', { class: on ? 'on' : '' }, b, picking ? null : h('button', { type: 'button', role: 'switch', class: 'sw', 'aria-checked': String(s.mode !== 'off'), 'aria-label': s.label + ', connected to DartPanel', disabled: !!s.busy, on: { click: function () { choose([s.id], s.mode === 'off' ? 'full' : 'off'); } } }));
  }
  function servers() {
    if (locked) return;
    var v = $('[data-view=servers]'), l = shown(), all = S.servers.length, list = $('#list'), n = picked.length;
    document.body.classList.toggle('picking', picking);
    $('#home').replaceChildren.apply($('#home'), [h('h1', { text: picking ? n + ' selected' : 'Servers' }), picking ? h('button', { type: 'button', class: 'btn ghost', text: 'All', on: { click: function () { var ids = l.map(function (s) { return s.id; }); picked = ids.every(function (i) { return picked.indexOf(i) >= 0; }) ? [] : ids; servers(); } } }) : null,
      all ? h('button', { type: 'button', class: 'btn ghost', text: picking ? 'Done' : 'Select', on: { click: function () { picking = !picking; picked = []; servers(); } } }) : null].filter(Boolean));
    $('.search').hidden = !all; $('#only').hidden = !all;
    var count = function (m) { return S.servers.filter(function (x) { return x.mode === m; }).length; };
    $('#only').replaceChildren(h('div', { class: 'share', 'aria-hidden': 'true' }, MODES.map(function (m) { var i = h('i', { class: m }); i.style.flexGrow = count(m); i.hidden = !count(m); return i; })),
      h('div', { class: 'cells' }, MODES.map(function (m) { return h('button', { type: 'button', class: m, 'aria-pressed': String(only === m), on: { click: function () { only = only === m ? '' : m; servers(); } } }, h('b', { text: count(m) }), h('span', { text: { full: 'Full access', monitor: 'Monitoring', off: 'Disconnected' }[m] })); })));
    $('#only').classList.toggle('some', !!only);
    if (!all) list.replaceChildren(h('li', { class: 'none' }, wire('off'), h('b', { text: 'No server yet' }), h('small', { text: 'Add a server with its address, user and key or password.' }), h('button', { type: 'button', class: 'btn', text: 'Add server', on: { click: function () { addServer(); } } })));
    else if (!l.length) list.replaceChildren(h('li', { class: 'none' }, h('b', { text: 'No server matches' }), h('small', { text: 'Check the address, or show all servers.' }), h('button', { type: 'button', class: 'btn ghost', text: 'Show all', on: { click: function () { find = ''; only = ''; $('.search input').value = ''; servers(); } } })));
    else list.replaceChildren.apply(list, l.map(item));
    $('#bulk').querySelectorAll('button').forEach(function (b) { b.disabled = !n; });
    v.classList.toggle('empty', !all);
  }
  function enter(id) { open = id; screen = 'server'; build(); go('access'); if (api.refresh) api.refresh(id); }
  function home() { screen = 'servers'; build(); }

  /* ---- add a server: details, then the server's identity, then a key of its own ---- */
  function addServer(d, said) {
    d = d || { label: '', ip: '', port: '22', user: 'root', how: 'key', secret: '', phrase: '' };
    var bad = h('p', { class: 'badmsg', role: 'alert', hidden: true }), slot = h('div', { class: 'two1' });
    function field(k, label, o) { var i = h('input', Object.assign({ class: 'field', name: 'dp-' + k, autocomplete: 'off', autocapitalize: 'none', autocorrect: 'off', spellcheck: 'false', on: { input: function () { d[k] = i.value; i.classList.remove('bad'); bad.hidden = true; } } }, o)); i.value = d[k]; return h('label', { class: 'f ' + k }, h('span', { text: label }), i); }
    function secret() {
      seg.forEach(function (b) { b.setAttribute('aria-pressed', String(b.dataset.how === d.how)); });
      if (d.how === 'pass') return slot.replaceChildren(field('secret', 'Password', { type: 'password', autocomplete: 'new-password' }));
      var t = h('textarea', { class: 'field', rows: '2', autocomplete: 'off', autocapitalize: 'none', spellcheck: 'false', placeholder: 'Paste the private key', on: { input: function () { d.secret = t.value; t.classList.remove('bad'); bad.hidden = true; } } }); t.value = d.secret;
      var file = h('input', { type: 'file', hidden: true, on: { change: function () { var f = file.files[0]; if (f && f.size < 65536) f.text().then(function (x) { d.secret = t.value = x; }); } } });
      slot.replaceChildren(h('label', { class: 'f secret' }, h('span', { text: 'Private key' }), t), h('button', { type: 'button', class: 'btn ghost', text: 'Choose a file', on: { click: function () { file.click(); } } }), file, field('phrase', 'Key passphrase, if it has one', { type: 'password', autocomplete: 'new-password' }));
    }
    var seg = [['key', 'Key'], ['pass', 'Password']].map(function (x) { return h('button', { type: 'button', class: 'chip', 'data-how': x[0], text: x[1], on: { click: function () { if (d.how === x[0]) return; d.how = x[0]; d.secret = d.phrase = ''; secret(); } } }); });
    function fail(k, t) { var i = form.querySelector('.' + k + ' .field'); i.classList.add('bad'); i.focus(); bad.textContent = t; bad.hidden = false; }
    var b = h('button', { class: 'btn big', text: 'Continue' });
    var form = h('form', { class: 'form', novalidate: true, on: { submit: function (e) {
      e.preventDefault(); d.ip = d.ip.trim(); d.user = d.user.trim(); d.label = d.label.trim();
      if (!address(d.ip)) return fail('ip', 'Enter an IP address, such as 203.0.113.24.');
      if (S.servers.some(function (s) { return s.ip === d.ip && String(s.port) === d.port; })) return fail('ip', 'This server is already in your list.');
      if (!/^\d+$/.test(d.port) || +d.port < 1 || +d.port > 65535) return fail('port', 'Enter a port from 1 to 65535.');
      if (!/^[a-z_][a-z0-9_-]*$/i.test(d.user)) return fail('user', 'Enter the user you sign in with.');
      if (!d.secret.trim()) return fail('secret', d.how === 'key' ? 'Paste the private key or choose its file.' : 'Enter the password.');
      b.disabled = true; b.textContent = 'Connecting…';
      api.probe({ ip: d.ip, port: d.port }).then(function (r) { if (sheet.open && form.isConnected) trust(d, r); }, function (e) { b.disabled = false; b.textContent = 'Continue'; bad.textContent = e; bad.hidden = false; });
    } } }, field('ip', 'IP address', { inputmode: 'url', placeholder: '203.0.113.24' }), field('port', 'Port', { inputmode: 'numeric', maxlength: '5' }), field('user', 'User'), field('label', 'Label', { autocapitalize: 'sentences', placeholder: 'Shop, Berlin…', maxlength: '40' }),
      h('div', { class: 'f how' }, h('span', { text: 'Sign in with' }), h('div', { class: 'chips' }, seg)), slot, bad, h('p', { class: 'safe' }, ico('lock'), h('span', { text: api.demo ? 'Demonstration: do not enter a real password or key.' : 'Used once to sign in, then forgotten. The phone keeps a key of its own.' })), b);
    secret(); show('Add server', [ways('one'), form]); if (said) { bad.textContent = said; bad.hidden = false; bad.scrollIntoView({ block: 'center' }); }
  }
  /* A password or key leaves the page only here, once, for the phone's own side. */
  function entry(d, seen) { var o = { label: d.label, ip: d.ip, port: +d.port, user: d.user, print: seen.print, type: seen.type || '' }; if (!api.demo) { o.how = d.how; o.secret = d.secret; o.phrase = d.phrase; } return o; }
  function address(v) { var p = v.split('.'); return p.length === 4 ? p.every(function (x) { return /^\d{1,3}$/.test(x) && +x < 256; }) : v.indexOf(':') >= 0 && /^[0-9a-f:]{2,39}$/i.test(v) && !/:::/.test(v) && (v.match(/::/g) || []).length < 2 && (v.indexOf('::') >= 0 || v.split(':').length === 8); }
  function trust(d, seen) {
    var print = seen.print, file = { 'ssh-ed25519': 'ed25519', 'ssh-rsa': 'rsa' }[seen.type] || (/^ecdsa/.test(seen.type) ? 'ecdsa' : 'ed25519');
    var b = h('button', { type: 'button', class: 'btn big', text: 'It matches, add server', on: { click: function () {
      b.disabled = true; b.textContent = 'Adding…';
      api.add([entry(d, seen)]).then(function (x) { if (x.failed.length) return addServer(d, x.failed[0].why); var ids = x.ids; d.secret = d.phrase = ''; sheet.close(); find = only = ''; home(); toast((d.label || d.ip) + ' added'); }, function (e) { addServer(d, e); });
    } } });
    show('Is this your server?', [h('p', { class: 'lead', text: 'First connection to ' + d.ip + '. Compare this fingerprint with the one your server shows.' }), h('div', { class: 'cmd' }, h('small', { text: 'Fingerprint' }), h('code', { text: print }), h('small', { text: 'See it on the server' }), h('code', { text: 'ssh-keygen -lf /etc/ssh/ssh_host_' + file + '_key.pub' })),
      h('ul', { class: 'means keep' }, h('li', { class: 'on' }, ico('check'), h('span', { text: 'A new key is made on this phone. It can only change DartPanel’s access.' })), h('li', { class: 'on' }, ico('check'), h('span', { text: (d.how === 'key' ? 'The key you gave' : 'The password') + ' is not kept.' })))], b);
  }

  /* ---- many servers from one JSON text ---- */
  function ways(w) { return h('div', { class: 'ways', role: 'group', 'aria-label': 'Add' }, [['one', 'One server', addServer], ['json', 'Many, from JSON', importJson]].map(function (x) { return h('button', { type: 'button', 'data-way': x[0], 'aria-pressed': String(w === x[0]), text: x[1], on: { click: function () { if (w !== x[0]) x[2](); } } }); })); }
  var EXAMPLE = '{\n  "servers": [\n    { "label": "Server 8", "ip": "192.0.2.8", "password": "example" },\n    { "label": "Server 9", "ip": "192.0.2.9", "port": 2222, "user": "admin", "password": "example" }\n  ]\n}';
  var FIELDS = ['label', 'ip', 'port', 'user', 'password', 'key', 'passphrase', 'fingerprint'];
  /* Answers one line for every entry. What is wrong is said without repeating a password or key. */
  function read(text) {
    var j, m, seen = {}; text = text.replace(/^\uFEFF/, '').trim();
    if (!text) throw 'Paste the JSON or choose its file.';
    try { j = JSON.parse(text); } catch (e) { m = /line (\d+)/.exec(e.message) || (/position (\d+)/.exec(e.message) || [])[1]; m = m && (m.length === 2 && typeof m !== 'string' ? m[1] : text.slice(0, +m).split('\n').length); throw 'This is not valid JSON' + (m ? ', see line ' + m : '') + '. In a key, write every line break as \\n.'; }
    j = Array.isArray(j) ? j : j && j.servers;
    if (!Array.isArray(j) || !j.length) throw 'No servers found. Put them in a list named "servers".';
    return j.map(function (o, n) {
      var d, bad = '', id;
      if (!o || typeof o !== 'object' || Array.isArray(o)) return { d: { label: 'Entry ' + (n + 1), ip: '' }, bad: 'Not a server' };
      function t(k) { return o[k] == null ? '' : String(o[k]); }
      d = { label: t('label').trim().slice(0, 40), ip: t('ip').trim(), port: t('port').trim() || '22', user: t('user').trim() || 'root', how: t('key') ? 'key' : 'pass', secret: t('key') || t('password'), phrase: t('passphrase'), print: t('fingerprint').trim().replace(/=+$/, '') };
      id = d.ip.toLowerCase() + ' ' + d.port;
      if (!address(d.ip)) bad = d.ip ? 'IP address is not valid' : 'IP address is missing';
      else if (!/^\d+$/.test(d.port) || +d.port < 1 || +d.port > 65535) bad = 'Port is not valid';
      else if (!/^[a-z_][a-z0-9_-]*$/i.test(d.user)) bad = 'User is not valid';
      else if (t('key') && t('password')) bad = 'Give a password or a key, not both';
      else if (!d.secret.trim()) bad = 'Password or key is missing';
      else if (d.how === 'key' && !/PRIVATE KEY/.test(d.secret)) bad = 'This is not a private key';
      else if (d.print && !/^SHA256:[A-Za-z0-9+\/]{43}$/.test(d.print)) bad = 'Fingerprint is not valid';
      else if (S.servers.some(function (s) { return s.ip.toLowerCase() + ' ' + s.port === id; })) bad = 'Already in your list';
      else if (seen[id]) bad = 'Twice in this file';
      seen[id] = 1;
      return { d: d, bad: bad, extra: Object.keys(o).filter(function (k) { return FIELDS.indexOf(k) < 0; }) };
    });
  }
  function importJson(keep) {
    var bad = h('p', { class: 'badmsg', role: 'alert', hidden: true });
    var t = h('textarea', { class: 'field', rows: '8', 'aria-label': 'JSON with your servers', autocomplete: 'off', autocapitalize: 'none', autocorrect: 'off', spellcheck: 'false', wrap: 'off', placeholder: EXAMPLE, on: { input: function () { t.classList.remove('bad'); bad.hidden = true; } } }); t.value = typeof keep === 'string' ? keep : '';
    var file = h('input', { type: 'file', accept: '.json,application/json,text/plain', hidden: true, on: { change: function () { var f = file.files[0]; if (f) f.text().then(function (x) { t.value = x; t.dispatchEvent(new Event('input')); }); file.value = ''; } } });
    var form = h('form', { class: 'form json', novalidate: true, on: { submit: function (e) { e.preventDefault(); var l; try { l = read(t.value); } catch (x) { if (typeof x !== 'string') throw x; t.classList.add('bad'); bad.textContent = x; bad.hidden = false; return t.focus(); } check(l, t.value); } } },
      h('div', { class: 'two2' }, h('button', { type: 'button', class: 'btn ghost', text: 'Choose a file', on: { click: function () { file.click(); } } }), h('button', { type: 'button', class: 'btn ghost', text: 'Use the example', on: { click: function () { t.value = EXAMPLE; t.dispatchEvent(new Event('input')); } } })), file, t, bad,
      h('p', { class: 'safe' }, ico('lock'), h('span', null, api.demo ? 'Demonstration: do not enter real passwords or keys. ' : 'Passwords and keys are used once, then forgotten. ', h('a', { href: (api.guide || '/docs/dartpanel-remote') + '#json', target: '_blank', rel: 'noopener', text: 'See the format' }))),
      h('button', { class: 'btn big', text: 'Check servers' }));
    show('Add server', [ways('json'), form]);
  }
  /* Every server is asked for its fingerprint first; nothing is sent to one that is not the server of the file. */
  function check(l, text) {
    var good = l.filter(function (x) { return !x.bad; }), waiting = good.length;
    var list = h('ul', { class: 'found' }), b = h('button', { type: 'button', class: 'btn big', on: { click: function () {
      var ok = l.filter(function (x) { return x.print && !x.bad && !x.done; }); b.disabled = true; b.textContent = 'Adding…';
      api.add(ok.map(function (x) { return entry(x.d, x.seen); })).then(function (r) { var ids = r.ids;
        r.failed.forEach(function (f) { ok[f.at].bad = f.why; ok[f.at] = null; }); ok.forEach(function (x) { if (x) { x.done = true; x.d.secret = x.d.phrase = ''; } });
        if (r.failed.length) { home(); return paint(); }
        l.forEach(function (x) { x.d.secret = x.d.phrase = ''; }); sheet.close(); find = only = ''; home(); toast(ids.length === 1 && ok[0] ? (ok[0].d.label || ok[0].d.ip) + ' added' : ids.length + ' servers added'); }, function (e) { paint(); toast(e); });
    } } });
    function paint() {
      var n = l.filter(function (x) { return x.print && !x.bad && !x.done; }).length, out = l.filter(function (x) { return x.bad; }).length;
      list.replaceChildren.apply(list, l.map(function (x) {
        return h('li', { class: x.bad ? 'no' : x.print ? 'on' : 'ask' }, ico(x.bad ? 'x' : x.print ? 'check' : 'clock'), h('div', { class: 'rt' }, h('b', { text: x.d.label || x.d.ip || 'No name' }), x.d.ip && x.d.label ? h('span', { text: x.d.ip + (x.d.port === '22' ? '' : ', port ' + x.d.port) }) : null,
          h('small', { text: x.bad || (x.done ? 'Added' : x.print ? (x.d.print ? 'Fingerprint matches the file' : 'Compare this fingerprint') : 'Connecting…') }), x.print && !x.d.print && !x.bad && !x.done ? h('code', { text: x.print }) : null, x.extra && x.extra.length ? h('small', { text: 'Not used: ' + x.extra.join(', ') }) : null));
      }));
      b.disabled = !!waiting || !n; b.textContent = waiting ? 'Connecting…' : n ? 'Add ' + n + (n === 1 ? ' server' : ' servers') : 'Nothing to add';
      say.textContent = l.length + (l.length === 1 ? ' server' : ' servers') + ' in the JSON' + (out ? ', ' + out + ' will be left out.' : '.');
    }
    var say = h('p', { class: 'lead', role: 'status' });
    show('Check your servers', [say, list], [b, h('button', { type: 'button', class: 'plain edit', text: 'Back to the JSON', on: { click: function () { importJson(text); } } })]); paint();
    good.forEach(function (x) { api.probe({ ip: x.d.ip, port: x.d.port }).then(function (r) { if (x.d.print && x.d.print !== r.print) x.bad = 'Fingerprint differs from the file. Not added.'; else { x.print = r.print; x.seen = r; } }, function () { x.bad = 'No answer'; }).then(function () { waiting--; if (list.isConnected) paint(); }); });
  }

  /* ---- settings of the app ---- */
  function settings() {
    return [h('div', { class: 'vh' }, h('h1', { text: 'Settings' })),
      h('div', { class: 'card rows' }, row('finger', 'App lock', 'Fingerprint, face or passcode', h('span', { class: 'badge ok', text: 'On' })), h('div', { class: 'row col' }, h('b', { text: 'Lock after' }), h('div', { class: 'chips' }, [[0, 'At once'], [1, '1 min'], [5, '5 min']].map(function (o) { return h('button', { type: 'button', class: 'chip', 'aria-pressed': String(S.lockAfter === o[0]), text: o[1], on: { click: function () { S.lockAfter = o[0]; api.lockAfter(o[0]); draw0(); } } }); })))),
      h('div', { class: 'card rows' }, row('lock', 'Kept on this phone only', 'Encrypted. No account, no copy at DartPanel'), row('port', 'Talks only to your servers', 'Straight over SSH, never through DartPanel'), api.source ? h('a', { class: 'row', href: api.source, target: '_blank', rel: 'noopener' }, h('span', { class: 'ri' }, ico('code')), h('div', { class: 'rt' }, h('b', { text: 'Open source' }), h('small', { text: 'Read and check the code on GitHub' })), h('span', { class: 'go' }, ico('prev'))) : row('code', 'Open source', 'Anyone can read and check the code')),
      h('div', { class: 'card rows' }, row('save', 'Encrypted backup', 'A file you keep, locked with your password', h('button', { type: 'button', class: 'btn ghost', text: 'Save', on: { click: function () { api.demo ? toast('Demonstration: no file is made') : backup(); } } })), api.demo ? null : row('prev', 'Restore a backup', 'Adds the servers of a file to this list', h('button', { type: 'button', class: 'btn ghost', text: 'Restore', on: { click: restore } }))),
      h('div', { class: 'card rows' }, h('a', { class: 'row', href: api.guide || '/docs/dartpanel-remote', target: '_blank', rel: 'noopener' }, h('span', { class: 'ri' }, ico('book')), h('div', { class: 'rt' }, h('b', { text: 'Guide' }), h('small', { text: 'How the app works, step by step' })), h('span', { class: 'go' }, ico('prev'))))];
  }

  function draw0() { var v = $('[data-view=settings]'); if (v) v.replaceChildren.apply(v, settings()); }
  /* The backup is locked with a password of its own; the phone's key store cannot leave the phone. */
  function askPassword(title, text, twice, verb, go) {
    var bad = h('p', { class: 'badmsg', role: 'alert', hidden: true });
    function f(label) { var i = h('input', { class: 'field', type: 'password', autocomplete: 'new-password', autocapitalize: 'none', spellcheck: 'false', on: { input: function () { bad.hidden = true; } } }); return [h('label', { class: 'f' }, h('span', { text: label }), i), i]; }
    var a = f('Password'), b = twice ? f('Password again') : null, ok = h('button', { class: 'btn big', text: verb });
    function no(t) { bad.textContent = t; bad.hidden = false; ok.disabled = false; ok.textContent = verb; }
    show(title, h('form', { class: 'form json', novalidate: true, on: { submit: function (e) { e.preventDefault(); var v = a[1].value; if (!v) return no('Enter a password.'); if (b && b[1].value !== v) return no('The two passwords are not the same.'); ok.disabled = true; ok.textContent = 'Working…'; go(v).then(function () { a[1].value = ''; if (b) b[1].value = ''; }, no); } } }, h('p', { class: 'lead', text: text }), a[0], b && b[0], bad, ok));
  }
  function backup() { askPassword('Save a backup', 'The file holds your servers and the phone’s keys. Choose a long password: whoever has the file can try passwords. Without it nobody can open the file.', true, 'Save backup', function (p) { return api.backup(p).then(function (ok) { sheet.close(); if (ok) toast('Backup saved'); }); }); }
  function restore() {
    api.pickBackup().then(function (ok) { if (ok) askPassword('Restore a backup', 'Servers that are already in your list stay as they are.', false, 'Restore', function (p) { return api.restore(p).then(function (n) { sheet.close(); toast(n ? n + (n === 1 ? ' server' : ' servers') + ' restored' : 'Nothing new in this file'); }); }); }, toast);
  }

  /* ---- one server: access ---- */
  function cable() {
    return svg('svg', { viewBox: '0 0 200 44', class: 'cable', 'aria-hidden': 'true' },
      svg('g', { class: 'lane out' }, svg('path', { class: 'base', d: 'M200 10H0' }), svg('path', { class: 'flow', d: 'M200 10H0' })),
      svg('g', { class: 'lane in' }, svg('path', { class: 'base', d: 'M0 34H200' }), svg('path', { class: 'flow', d: 'M0 34H200' })),
      svg('g', { class: 'loose' }, svg('path', { d: 'M0 14C34 14 40 36 70 33' }), svg('path', { d: 'M200 14C166 14 160 36 130 33' }), svg('path', { class: 'plug', d: 'M70 25v16M71 29h7M71 37h7M130 25v16' })));
  }
  function accessView() {
    var s = cur();
    var rail = h('div', { class: 'rail', role: 'radiogroup', 'aria-label': 'What DartPanel may do on this server' }, h('div', { class: 'thumb' }),
      MODES.map(function (m, i) { return h('button', { type: 'button', role: 'radio', 'data-m': m, on: { click: function () { if (!rail.moved) want(m); }, keydown: function (e) { var d = /Right|Down/.test(e.key) ? 1 : /Left|Up/.test(e.key) ? -1 : 0; if (d && /^Arrow/.test(e.key)) { e.preventDefault(); rail.querySelectorAll('button')[(i + d + 3) % 3].focus(); } } } }, ico(GLYPH[m]), h('span', { text: SHORT[m] })); }));
    drag(rail);
    return h('section', { class: 'view', 'data-view': 'access', 'aria-label': 'Access' },
      h('div', { class: 'hero' },
        h('div', { class: 'wire' }, h('div', { class: 'node dp' }, h('img', { src: 'mark.png', alt: '' }), h('b', { text: 'DartPanel' })), h('div', { class: 'mid' }, h('small', { class: 'up', text: 'Readings' }), cable(), h('small', { class: 'down', text: 'Commands' })), h('div', { class: 'node' }, ico('server'), h('b', { text: 'Server' }))),
        h('h2', { id: 'modeName' }), h('p', { id: 'modeSay', 'aria-live': 'polite' }), rail),
      h('div', { class: 'card timer', id: 'timer' }),
      h('div', { class: 'card rows' },
        row('log', 'Log lines while monitoring', 'Passwords and tokens are cut out', h('button', { type: 'button', role: 'switch', class: 'sw logs', 'aria-label': 'Log lines while monitoring', on: { click: function () { var on = !cur().logs; act([open], { do: 'logs', on: on }, on ? 'Log lines are sent' : 'Log lines are not sent'); } } })),
        h('div', { id: 'last' }), h('div', { id: 'agent' })));
  }
  function want(m) { var s = cur(); if (m === s.mode && !s.back) return place(MODES.indexOf(m)); choose([s.id], m); }
  function row(i, t, s, end) { return h('div', { class: 'row' }, h('span', { class: 'ri' }, ico(i)), h('div', { class: 'rt' }, h('b', { text: t }), s ? h('small', { text: s }) : null), end); }
  function place(i) { var r = $('.rail'); if (r) r.style.setProperty('--at', i); }
  function drag(r) {
    var x0, w, from, at;
    r.addEventListener('pointerdown', function (e) { if (e.button) return; x0 = e.clientX; w = r.clientWidth / 3; from = MODES.indexOf(cur().mode); r.moved = false; at = from; });
    window.addEventListener('pointermove', function (e) {
      if (x0 == null) return; var d = e.clientX - x0;
      if (!r.moved && Math.abs(d) < 8) return; r.moved = true; r.classList.add('drag'); at = Math.max(0, Math.min(2, from + d / w * (getComputedStyle(r).direction === 'rtl' ? -1 : 1))); place(at);
    });
    ['pointerup', 'pointercancel'].forEach(function (n) { window.addEventListener(n, function () { if (x0 == null) return; x0 = null; r.classList.remove('drag'); if (!r.moved) return; at = Math.round(at); place(at); if (n === 'pointerup') want(MODES[at]); else place(from); setTimeout(function () { r.moved = false; }, 0); }); });
  }
  var SPANS = [['30 min', 18e5], ['2 hours', 72e5], ['1 day', 864e5], ['7 days', 6048e5]];
  function timer() {
    var t = $('#timer'), s = cur(); t.hidden = s.mode === 'full' && !s.back;
    if (s.back) {
      t.className = 'card timer live';
      t.replaceChildren(svg('svg', { viewBox: '0 0 64 64', class: 'ring', 'aria-hidden': 'true' }, svg('circle', { cx: 32, cy: 32, r: 28 }), svg('circle', { cx: 32, cy: 32, r: 28, class: 'arc', pathLength: 100 })), h('div', { class: 'rt' }, h('b', { class: 'num' }), h('small', { text: 'Then back to ' + NAME[s.back].toLowerCase() })),
        h('button', { type: 'button', class: 'btn ghost', text: 'End now', on: { click: function () { act([open], { do: 'close' }, 'Full access ended'); } } }));
    } else if (!t.hidden) {
      t.className = 'card timer';
      t.replaceChildren(h('div', { class: 'th' }, ico('clock'), h('div', { class: 'rt' }, h('b', { text: 'Full access for a while' }), h('small', { text: 'It closes again by itself' }))),
        h('div', { class: 'chips' }, SPANS.map(function (x) { return h('button', { type: 'button', class: 'chip', text: x[0], on: { click: function () { openSheet({ title: 'Full access for ' + x[0] + '?', text: 'Afterwards ' + cur().label + ' goes back to ' + NAME[cur().mode].toLowerCase() + ' by itself.', verify: true, verb: 'allow', go: function () { return act([open], { ms: x[1], label: x[0] }, 'Full access for ' + x[0]); } }); } } }); })));
    }
    beat();
  }
  function beat() {
    if (!S || app.hidden) return;
    S.servers.forEach(function (s) { if (s.back && !s.busy && s.until <= Date.now()) { s.busy = 'x'; act([s.id], { do: 'close' }, 'Full access ended'); } });
    app.querySelectorAll('[data-t]').forEach(function (e) { var s = names([+e.dataset.t])[0]; if (s) e.textContent = word(s); });
    var s = screen === 'server' && cur(), n = $('#timer .num'); if (!s || !s.back || !n) return;
    var ms = s.until - Date.now(); n.textContent = left(ms); $('#timer .arc').style.strokeDashoffset = 100 - Math.max(0, Math.min(1, ms / s.span)) * 100;
  }
  function access() {
    var s = cur(), was = document.body.dataset.link, m = s.mode;
    document.body.dataset.mode = m; clearTimeout(linkT);
    function set(l) { document.body.dataset.link = l; $('#modeSay').textContent = s.error || SAY[l]; $('#modeName').textContent = l === 'wait' ? 'Connecting' : NAME[l]; }
    if (access.id === s.id && (was === 'off' || was === 'wait') && m !== 'off') { set('wait'); linkT = setTimeout(function () { if (screen === 'server') set(m); }, 1700); } else set(m);
    access.id = s.id; place(MODES.indexOf(m)); $('.rail').classList.toggle('timed', !!s.back);
    app.querySelectorAll('.rail button').forEach(function (b) { var on = b.dataset.m === m; b.setAttribute('aria-checked', on ? 'true' : 'false'); b.tabIndex = on ? 0 : -1; });
    $('.sw.logs').setAttribute('aria-checked', String(s.logs));
    var a = s.activity[0]; $('#last').replaceChildren(row('list', a ? a.what : 'No activity yet', a ? (a.kind === 'you' ? 'By you, ' : 'DartPanel, ') + ago(a.at) + (ago(a.at) === 'now' ? '' : ' ago') : 'Nothing recorded on this server', h('button', { type: 'button', class: 'btn ghost', text: 'View', on: { click: function () { go('activity'); } } })));
    $('#agent').replaceChildren(row('server', 'Agent', s.agent, h('span', { class: 'badge ' + (s.running === false ? 'warn' : 'ok'), text: s.running === false ? 'Not running' : 'Running' })));
    timer();
  }

  /* ---- one server: activity, ports, details ---- */
  function activity() {
    var l = cur().activity.filter(function (a) { return kinds === 'all' || a.kind !== 'read'; });
    return [h('div', { class: 'vh' }, h('h2', { text: 'Activity' }), h('div', { class: 'chips' }, [['changes', 'Changes'], ['all', 'With readings']].map(function (k) { return h('button', { type: 'button', class: 'chip' + (kinds === k[0] ? ' on' : ''), 'aria-pressed': kinds === k[0] ? 'true' : 'false', text: k[1], on: { click: function () { kinds = k[0]; draw('activity'); } } }); }))),
      h('p', { class: 'hint', text: api.demo ? 'Kept on this server: what DartPanel and you did here.' : 'What DartPanel did, from the server’s own record, and what you did from this phone.' }),
      l.length ? h('ol', { class: 'line' }, l.map(function (a) { return h('li', { class: a.kind }, h('div', null, h('b', { text: a.what }), h('small', { text: { you: 'By you', read: 'DartPanel, read only', change: 'DartPanel, change', sensitive: 'DartPanel, sensitive' }[a.kind] })), h('time', { text: ago(a.at) })); })) : h('p', { class: 'hint', text: 'Nothing recorded yet.' })];
  }
  function ports() {
    function list(open) { if (!cur().ports.some(function (p) { return !!p.open === open; })) return h('p', { class: 'hint', text: 'None' }); return h('div', { class: 'card rows' }, cur().ports.filter(function (p) { return !!p.open === open; }).map(function (p) { return h('div', { class: 'row' }, h('span', { class: 'pn', text: p.port }), h('div', { class: 'rt' }, h('b', { text: p.prog })), h('span', { class: 'badge' + (open ? ' warn' : ''), text: open ? 'Network' : 'Local' })); })); }
    return [h('div', { class: 'vh' }, h('h2', { text: 'Ports' })), h('h3', { text: 'Reachable from the network' }), list(true), h('h3', { text: 'This server only' }), list(false),
      h('h3', { text: 'Out to DartPanel' }), h('div', { class: 'card rows' }, cur().mode === 'off' ? row('cut', 'No connection', 'The agent is disconnected') : cur().linked === false ? row('cut', 'Not connected now', 'The agent has no connection at this moment') : row('port', 'Encrypted connection', 'Opened by this server, port 8443', h('span', { class: 'badge ok', text: 'Up' })))];
  }
  function details() {
    var s = cur(), i = h('input', { class: 'field', 'aria-label': 'Label', maxlength: '40', autocomplete: 'off' }); i.value = s.label;
    return [h('div', { class: 'vh' }, h('h2', { text: 'Server' })),
      h('form', { class: 'card lab', on: { submit: function (e) { e.preventDefault(); var v = i.value.trim(); if (!v) { i.classList.add('bad'); return i.focus(); } api.label(s.id, v).then(function () { $('.back b').textContent = v; toast('Label saved'); }, toast); } } }, h('b', { text: 'Label' }), h('div', null, i, h('button', { class: 'btn', text: 'Save' }))),
      h('div', { class: 'card rows' }, row('pin', 'Address', s.ip + (s.port === 22 ? '' : ', port ' + s.port)), row('phone', 'User', s.user), row('key', 'Key of this phone', 'Can only change DartPanel’s access'), h('div', { class: 'row col' }, h('b', { text: 'Server fingerprint' }), h('code', { text: s.print }), h('small', { text: 'If it ever changes, the app stops and warns you.' }))),
      h('div', { class: 'card rows' }, h('button', { type: 'button', class: 'row bye', on: { click: function () { openSheet({ title: 'Remove ' + s.label + ' from this phone?', text: 'The phone’s key is removed from the server. DartPanel’s access stays as it is now.', danger: true, verb: 'remove', go: function () { api.remove(s.id).then(function (gone) { home(); toast(gone === false ? s.label + ' removed here. It did not answer, so the old key line is still on the server.' : s.label + ' removed'); }, toast); } }); } } }, h('span', { class: 'ri' }, ico('bin')), h('b', { text: 'Remove from this phone' })))];
  }
  var VIEW = { activity: activity, ports: ports, details: details };
  function draw(n) { var v = $('[data-view=' + n + ']'); if (v) v.replaceChildren.apply(v, VIEW[n]()); }
  function go(t) { tab = t; document.body.dataset.tab = t; app.querySelectorAll('[data-go]').forEach(function (b) { if (b.dataset.go === t) { b.setAttribute('aria-current', 'page'); $('nav').style.setProperty('--i', b.dataset.i); } else b.removeAttribute('aria-current'); }); $('main').scrollTop = 0; }

  /* The dock floats over the page; its light slides to the chosen section. */
  function bar(items) {
    var b = items.map(function (t, i) { return h('button', { type: 'button', 'data-go': t[3] ? null : t[0], 'data-i': i, class: t[3] ? 'plus' : null, 'aria-label': t[3] ? t[2] : null, on: { click: function () { t[3] ? t[3]() : go(t[0]); } } }, ico(t[1]), t[3] ? null : h('span', { text: t[2] })); });
    var n = h('nav', { class: 'dock', 'aria-label': 'Sections' }, h('i', { class: 'light' }), b); n.style.setProperty('--n', items.length); return n;
  }
  function build() {
    if (locked) return;
    clearTimeout(linkT); picking = false; picked = [];
    var inp, s = screen === 'server' && cur(); if (!s && screen === 'server') screen = 'servers';
    document.body.dataset.screen = screen; document.body.classList.remove('picking');
    if (s) {
      access.id = 0;
      app.replaceChildren(h('header', { class: 'back' }, h('button', { type: 'button', 'aria-label': 'All servers', on: { click: home } }, ico('prev')), h('div', { class: 'rt' }, h('b', { text: s.label }), h('small', { text: s.ip }))),
        h('main', null, accessView(), Object.keys(VIEW).map(function (n) { return h('section', { class: 'view', 'data-view': n, 'aria-label': n }); })),
        bar([['access', 'dial', 'Access'], ['activity', 'list', 'Activity'], ['ports', 'port', 'Ports'], ['details', 'server', 'Server']]));
      Object.keys(VIEW).forEach(draw); access();
    } else {
      app.replaceChildren(h('main', null,
        h('section', { class: 'view', 'data-view': 'servers', 'aria-label': 'Servers' }, h('div', { class: 'vh', id: 'home' }), h('div', { id: 'only', role: 'group', 'aria-label': 'Show by access' }), h('label', { class: 'search' }, ico('find'), inp = h('input', { type: 'search', placeholder: 'Search by IP or label', 'aria-label': 'Search by IP or label', autocomplete: 'off', autocapitalize: 'none', autocorrect: 'off', spellcheck: 'false', on: { input: function () { find = inp.value; servers(); } } })),
          null, h('ul', { class: 'card list', id: 'list' }), h('button', { type: 'button', class: 'row bye lockapp', on: { click: function () { if (api.lock) api.lock(); else ask(); } } }, h('span', { class: 'ri' }, ico('lock')), h('b', { text: 'Lock app' }))),
        h('section', { class: 'view', 'data-view': 'settings', 'aria-label': 'Settings' }, settings())),
        bar([['servers', 'server', 'Servers'], ['add', 'plus', 'Add server', function () { addServer(); }], ['settings', 'gear', 'Settings']]),
        h('div', { id: 'bulk', class: 'dock', role: 'group', 'aria-label': 'Change the selected servers' }, MODES.map(function (m) { return h('button', { type: 'button', 'data-b': m, on: { click: function () { choose(picked.slice(), m); } } }, ico(GLYPH[m]), h('span', { text: { full: 'Full', monitor: 'Monitor', off: 'Disconnect' }[m] })); })));
      inp.value = find; servers(); go('servers');
    }
    gate.hidden = true; app.hidden = false;
  }
  function ask() {
    var b = h('button', { type: 'button', class: 'touch', 'aria-label': 'Unlock', on: { click: function () { api.demo ? enterApp() : unlock(); } } }, ico('finger')), note = h('small', { text: 'Touch to unlock' });
    function enterApp() { locked = false; b.classList.add('ok'); setTimeout(function () { screen = 'servers'; find = only = ''; build(); }, 420); }
    function unlock() {
      if (b.disabled) return; b.disabled = true;
      api.unlock().then(function (r) { S = r.s; enterApp(); if (r.said) setTimeout(function () { toast(r.said); }, 900); }, function (e) {
        b.disabled = false; if (e !== 'nolock') return; note.textContent = 'Set a screen lock on this phone first. It protects your servers.';
        if (!gate.querySelector('.btn')) note.after(h('button', { type: 'button', class: 'btn', text: 'Open phone settings', on: { click: function () { api.setLock(); } } }));
      });
    }
    app.hidden = true; gate.hidden = false;
    gate.replaceChildren(h('div', { class: 'gbox' }, h('img', { src: 'icon.png', alt: '' }), h('h1', { text: 'DartPanel Remote' }), h('p', { text: 'Your servers are encrypted on this phone.' }), b, note));
    b.focus({ preventScroll: true }); if (!api.demo && !document.hidden) unlock();
  }
  api.on(function (s) {
    S = s; if (app.hidden) return;
    if (screen === 'server') { if (!cur()) return home(); access(); ['activity', 'ports'].forEach(draw); }
    else { servers(); var v = $('[data-view=settings]'); v.replaceChildren.apply(v, settings()); }
  });
  tick = setInterval(beat, 1000);
  /* The phone's Back button: closes the sheet, ends choosing, or goes up one step. */
  window.dpBack = function () {
    if (sheet.open) { sheet.close(); return true; }
    if (app.hidden) return false;
    if (picking) { picking = false; picked = []; servers(); return true; }
    if (screen === 'server') { if (tab !== 'access') go('access'); else home(); return true; }
    if (tab === 'settings') { go('servers'); return true; }
    return false;
  };
  if (!api.demo) { api.onLock(function () { locked = true; picking = false; picked = []; if (sheet.open) sheet.close(); S = { servers: [], lockAfter: 1 }; toastEl.className = ''; app.replaceChildren(); ask(); }); api.onAsk(function () { var b = gate.querySelector('.touch'); if (!gate.hidden && b) b.click(); }); ask(); }
  else api.get().then(function (s) { S = s; if (embed || location.hash === '#open') build(); else ask(); });
})();
