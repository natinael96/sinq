/* The home page: the seven knots that turn the sky, and the prayer rope. */
(function () {
'use strict';
var $ = function (i) { return document.getElementById(i); }, S = window.Sinq;
var still = matchMedia('(prefers-reduced-motion:reduce)').matches;
var HOURS = [['ጸሎተ ነግህ',6],['ጸሎተ ሠለስት',9],['ጸሎተ ቀትር',12],['ጸሎተ ተሰዓት',15],['ጸሎተ ሰርክ',18],['ጸሎተ ንዋም',21],['መንፈቀ ሌሊት',24]];
function at(i) { return [7 + i * 86 / 6, 12 + 62 * 4 * (i / 6) * (1 - i / 6)]; }

/* the cord, twisted from two threads */
var d = 'M-12 -60 Q0 0 ';
for (var i = 0; i <= 60; i++) d += (i ? ' L' : '') + at(i / 10).join(' ');
d += ' Q100 0 112 -60';
var NS = 'http://www.w3.org/2000/svg', rope = $('rope');
[['#1b1a17', 7, ''], ['#8a8272', 3, '3 6']].forEach(function (c) {
  var p = document.createElementNS(NS, 'path');
  p.setAttribute('d', d); p.setAttribute('fill', 'none'); p.setAttribute('stroke', c[0]); p.setAttribute('stroke-width', c[1]);
  if (c[2]) p.setAttribute('stroke-dasharray', c[2]);
  p.setAttribute('vector-effect', 'non-scaling-stroke');
  rope.querySelector('svg').appendChild(p);
});
function knotImg(src, cls) { var m = new Image(); m.src = 'img/' + src + '.webp'; m.alt = ''; if (cls) m.className = cls; return m; }
var knots = HOURS.map(function (h, i) {
  var b = document.createElement('button'), p = at(i);
  b.type = 'button'; b.className = 'knot'; b.style.left = p[0] + '%'; b.style.top = p[1] + '%';
  b.lang = 'am'; b.setAttribute('aria-label', h[0]);
  b.append(knotImg('knot-black'), knotImg('knot-gold', 'gold'));
  b.onclick = function () { goTo(h[1] + .2, false); };
  rope.appendChild(b);
  return b;
});

var t = S.now(), live = true, run = 0;
function write(el, s) { if (el.textContent !== s) el.textContent = s; }
function show() {
  S.paint(t);
  var h = (t % 24 + 24) % 24, i = h < 6 ? 6 : Math.floor((h - 6) / 3);
  knots.forEach(function (k, j) { k.classList.toggle('past', j < i); k.classList.toggle('now', j === i); });
  write($('name'), HOURS[i][0]);
  write($('when'), live ? 'The prayer for now' : 'Prayed at ' + String(HOURS[i][1] % 24).padStart(2, '0') + ':00');
  $('back').hidden = live;
}
function goTo(to, keep) {
  cancelAnimationFrame(run); live = keep;
  if (still) { t = to; show(); return; }
  var from = t, s = performance.now();
  (function step(n) {
    var p = Math.max(0, Math.min(1, (n - s) / 1300)), e = p < .5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2;
    t = from + (to - from) * e; show();
    if (p < 1) run = requestAnimationFrame(step);
  })(s);
}
$('back').onclick = function () { goTo(S.now(), true); knots[0].parentNode.querySelector('.now').focus({ preventScroll: true }); };
S.draw = function () { if (live) t = S.now(); show(); };
S.draw();

/* forty-one knots, and the cross below them */
var GEEZ = ['','፩','፪','፫','፬','፭','፮','፯','፰','፱'], TENS = ['','፲','፳','፴','፵'];
var CROSS = [[0,1],[0,1.75],[-.75,1.75],[.75,1.75],[0,2.5],[0,3.2]];
var box = $('beads').firstElementChild, n = 6;
for (var k = 0; k < 41 + CROSS.length; k++) box.appendChild(document.createElement('span'));
function beads() {
  var g = innerWidth <= 560 ? 40 : 52;
  [].forEach.call(box.children, function (e, i) {
    var x = Math.sin(i * 1.7) * 2, y = -i * g;
    if (i > 40) { x = CROSS[i - 41][0] * g; y = CROSS[i - 41][1] * g; e.style.scale = '.78'; }
    e.style.left = x + 'px'; e.style.top = y + 'px'; e.style.rotate = i * 67 + 'deg';
    e.classList.toggle('on', i === n);
  });
  box.style.transform = 'translateY(' + n * g + 'px)';
  $('n').textContent = TENS[(n + 1) / 10 | 0] + GEEZ[(n + 1) % 10] + ' ከ፵፩';
}
$('beads').onclick = function () { n = (n + 1) % 41; beads(); };
addEventListener('resize', beads);
beads();
})();
