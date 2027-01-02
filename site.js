/* Sinq site behaviour. It contacts nobody, like the app: the only request here
   is the feedback form, and only when its button is pressed. */
(function () {
'use strict';
var $ = function (i) { return document.getElementById(i); };

/* ---- the sky: hour of the day, then its colours from the top to the ground ---- */
var SKY = [[0,'04110e','0b2a25','1a473c'],[4.5,'08211f','1f4a47','6a6a4e'],[6,'5d9190','d3cfa6','f5bd72'],[9,'78b2ab','c3dac6','f4e4b0'],
  [12,'62a8a6','a6d1c5','ecebcc'],[15,'79ab9d','d3d6aa','f3cf83'],[17.2,'5f9188','d9b878','f0a04e'],[18.4,'143f3c','7d6444','e0873c'],
  [20,'0a2926','1b4a42','7a5636'],[21.5,'06201c','103a33','2a5546'],[24,'04110e','0b2a25','1a473c']];
function rgb(h) { return [0, 2, 4].map(function (i) { return parseInt(h.substr(i, 2), 16); }); }
function colours(t) {
  var k = 1; while (SKY[k][0] < t) k++;
  var p = SKY[k - 1], q = SKY[k], f = (t - p[0]) / (q[0] - p[0]);
  return [1, 2, 3].map(function (c) {
    var x = rgb(p[c]), y = rgb(q[c]);
    return 'rgb(' + x.map(function (v, i) { return Math.round(v + (y[i] - v) * f); }) + ')';
  });
}
var sky = $('sky'), orb = $('orb'), stars = $('stars');
function paint(t) {
  if (!sky) return;
  var h = (t % 24 + 24) % 24, col = colours(h), day = h >= 6 && h < 18, W = sky.clientWidth, H = sky.clientHeight;
  sky.style.setProperty('--a', col[0]); sky.style.setProperty('--b', col[1]); sky.style.setProperty('--c', col[2]);
  sky.style.setProperty('--on', h > 5.7 && h < 17.7 ? '#14241d' : '#f7f1dc');
  var f = ((h - 6 + 24) % 12) / 12;
  orb.style.transform = 'translate(' + W * (.5 - .46 * Math.cos(Math.PI * f)) + 'px,' + H * (.66 - .52 * Math.sin(Math.PI * f)) + 'px)';
  orb.style.setProperty('--disc', day ? '#fbe7ae' : '#6f8d7f');
  orb.style.setProperty('--halo', day ? '#f8dc8caa' : '#dfe9dc33');
  orb.classList.add('up');
  stars.style.opacity = h < 4.5 || h > 20 ? 1 : h < 6 ? (6 - h) / 1.5 : h > 18 ? (h - 18) / 2 : 0;
}
function scatter() {
  if (!stars) return;
  var r = Math.min(2, window.devicePixelRatio || 1), W = stars.width = stars.clientWidth * r, H = stars.height = stars.clientHeight * r;
  var x = stars.getContext('2d'), s = 7, R = function () { return (s = s * 16807 % 2147483647) / 2147483647; };
  for (var i = 0; i < 150; i++) {
    x.globalAlpha = .25 + R() * .7; x.fillStyle = '#f7f1dc'; x.beginPath();
    x.arc(R() * W, R() * H, (.5 + R() * 1.1) * r, 0, 7); x.fill();
  }
}
function now() { var d = new Date(); return d.getHours() + d.getMinutes() / 60; }
/* home.js turns the sky by its knots, so it replaces draw */
var Sinq = window.Sinq = { now: now, paint: paint, draw: function () { paint(now()); } };

/* the hours on the Guide: the knot of this hour is gold */
var hours = document.querySelectorAll('[data-hour]');
function mark() {
  var h = now(), at = -1;
  hours.forEach(function (li, i) { if (h >= +li.dataset.hour) at = i; });
  if (h < 6) at = hours.length - 1;
  hours.forEach(function (li, i) { li.classList.toggle('now', i === at); });
}

/* ---- the red line ---- */
var line = $('line');
function place() {
  if (!line) return;
  var p = window.scrollY / Math.max(1, document.documentElement.scrollHeight - innerHeight), w = document.documentElement.clientWidth;
  p = Math.max(0, Math.min(1, p));
  line.children[0].style.transform = 'scaleX(' + p + ')';
  line.children[1].style.transform = 'translateX(' + (p * (w - 20) + 10) + 'px)';
}
function fit() { Sinq.draw(); scatter(); place(); }
addEventListener('scroll', place, { passive: true });
addEventListener('resize', fit);
if (hours.length) mark();
fit();
setInterval(function () { Sinq.draw(); if (hours.length) mark(); }, 60000);

/* ---- the theme: the phone's own, light, or dark. Kept in this browser only. ---- */
var btn = $('theme-btn'), root = document.documentElement, ORDER = ['system', 'light', 'dark'];
if (btn) {
  var said = { system: 'Colours: as your device', light: 'Colours: light', dark: 'Colours: dark' };
  var current = function () { return root.getAttribute('data-theme') || 'system'; };
  btn.hidden = false;
  btn.textContent = said[current()];
  btn.addEventListener('click', function () {
    var next = ORDER[(ORDER.indexOf(current()) + 1) % 3];
    if (next === 'system') root.removeAttribute('data-theme'); else root.setAttribute('data-theme', next);
    try { if (next === 'system') localStorage.removeItem('sinq-theme'); else localStorage.setItem('sinq-theme', next); } catch (e) { /* not remembered */ }
    btn.textContent = said[next];
  });
}

/* ---- the feedback form ----
   It works without this, as a plain POST that ends on thanks.html. This keeps
   the reader on the page, so a message that fails to send is still in the box. */
var form = $('feedback-form'), status = $('form-status');
var send = form && form.querySelector('button[type="submit"]');
if (form && status && send) {
  var label = send.textContent;
  var say = function (text, ok) { status.textContent = text; status.className = 'form-status ' + (ok ? 'ok' : 'bad'); };
  form.addEventListener('submit', function (e) {
    if (!form.checkValidity()) return;
    e.preventDefault();
    var data = {};
    new FormData(form).forEach(function (v, k) { data[k] = v; });
    send.disabled = true; send.textContent = 'Sending…'; say('', true);
    fetch(form.action, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
      body: JSON.stringify(data)
    }).then(function (r) {
      return r.json().catch(function () { return { ok: r.ok }; });
    }).then(function (out) {
      if (!out.ok) throw new Error(out.error || 'It did not send.');
      form.reset(); say('Thank you. Your message arrived.', true);
    }).catch(function (err) {
      say(err.message || 'It did not send. Please try again.', false);
    }).then(function () { send.disabled = false; send.textContent = label; });
  });
}
})();
