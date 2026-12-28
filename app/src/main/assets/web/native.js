/* The page's side of the bridge to the phone (MainActivity.kt). The page itself has no network. */
(function () {
  'use strict';
  var n = 0, wait = {}, subs = [], locks = [], asks = [];
  function call(m) { var id = ++n, a = [].slice.call(arguments, 1); return new Promise(function (ok, no) { wait[id] = [ok, no]; window.dpNative.postMessage(JSON.stringify({ id: id, m: m, a: a })); }); }
  window.dpNative.onmessage = function (e) {
    var d = JSON.parse(e.data), w;
    if (d.ev === 'state') return subs.forEach(function (f) { f(d.s); });
    if (d.ev === 'lock') return locks.forEach(function (f) { f(); });
    if (d.ev === 'ask') return asks.forEach(function (f) { f(); });
    w = wait[d.id]; delete wait[d.id]; if (w) 'e' in d ? w[1](d.e) : w[0](d.r);
  };
  window.RemoteAPI = {
    onAsk: function (f) { asks.push(f); },
    demo: false, guide: 'https://dartpanel.com/docs/dartpanel-remote', source: 'https://github.com/dartpanelhq/dartpanel-remote',
    on: function (f) { subs.push(f); }, onLock: function (f) { locks.push(f); },
    unlock: function () { return call('unlock'); }, setLock: function () { return call('setlock'); }, lock: function () { return call('lock'); },
    verify: function () { return call('verify'); }, act: function (ids, a) { return call('act', ids, a); }, refresh: function (id) { return call('refresh', id); },
    probe: function (d) { return call('probe', { ip: d.ip, port: +d.port }); }, add: function (l) { return call('add', l); },
    label: function (id, t) { return call('label', id, t); }, remove: function (id) { return call('remove', id); }, lockAfter: function (k) { return call('lockAfter', k); },
    backup: function (p) { return call('backup', p); }, pickBackup: function () { return call('pickBackup'); }, restore: function (p) { return call('restore', p); }
  };
})();
