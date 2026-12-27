// Apply the saved theme before first paint. External file: the CSP blocks inline scripts.
(function () {
  try {
    var t = localStorage.getItem('sinq-theme');
    if (t === 'light' || t === 'dark') document.documentElement.setAttribute('data-theme', t);
  } catch (e) {}
})();
