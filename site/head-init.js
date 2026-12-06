// Runs before first paint, so the right platform tab is showing without a flash.
(() => {
  const root = document.documentElement;
  root.classList.add("js");
  const android = /Android/i.test(navigator.userAgent);
  if (android) root.dataset.os = "android";
  root.dataset.dock = android ? "android" : "mac";
  const wanted = location.hash.slice(1);
  root.dataset.tab = wanted === "android" || wanted === "mac" ? wanted : android ? "android" : "mac";
})();
