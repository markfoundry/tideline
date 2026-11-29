(() => {
  "use strict";

  const REPO = "markfoundry/tideline";
  const RELEASES = `https://github.com/${REPO}/releases`;
  const root = document.documentElement;

  // Which download to lead with.
  if (/Android/i.test(navigator.userAgent)) root.dataset.os = "android";

  // Release links: the buttons start on the releases page and are upgraded to the real files.
  const CACHE_KEY = "tideline-latest-release";

  async function latestRelease() {
    try {
      const cached = JSON.parse(sessionStorage.getItem(CACHE_KEY));
      if (cached && Date.now() - cached.at < 10 * 60 * 1000) return cached.data;
    } catch (_) { /* no storage: fetch every time */ }

    const res = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
      headers: { Accept: "application/vnd.github+json" },
    });
    let data;
    if (res.status === 404) {
      data = { none: true };
    } else if (res.ok) {
      const json = await res.json();
      data = {
        tag: json.tag_name,
        page: json.html_url,
        published: json.published_at,
        assets: (json.assets || []).map((a) => ({ name: a.name, url: a.browser_download_url, size: a.size })),
      };
    } else {
      throw new Error(`GitHub answered ${res.status}`);
    }
    try { sessionStorage.setItem(CACHE_KEY, JSON.stringify({ at: Date.now(), data })); } catch (_) { /* fine */ }
    return data;
  }

  function showRelease(data) {
    if (data.none) {
      root.dataset.state = "none";
      document.querySelectorAll("[data-dl]").forEach((a) => { a.href = RELEASES; });
      return;
    }
    const pick = (re) => data.assets.find((a) => re.test(a.name));
    const files = { mac: pick(/^Tideline-macOS-.*\.zip$/), android: pick(/^Tideline-.*\.apk$/) };
    document.querySelectorAll("[data-dl]").forEach((a) => {
      const file = files[a.dataset.dl];
      a.href = file ? file.url : data.page;
    });
    const version = String(data.tag || "").replace(/^v/, "");
    if (version) {
      const when = data.published
        ? new Intl.DateTimeFormat("en", { day: "numeric", month: "short", year: "numeric" }).format(new Date(data.published))
        : "";
      document.querySelectorAll("[data-release]").forEach((el) => {
        el.textContent = `Version ${version}${when ? `, ${when}` : ""}.`;
      });
      document.querySelectorAll("[data-release-note]").forEach((el) => {
        el.textContent = `The latest is ${version}.`;
      });
    }
  }

  latestRelease().then(showRelease).catch(() => { /* keep the releases page links */ });

  // Copy buttons for the paste-in-Terminal blocks.
  document.querySelectorAll("[data-copy]").forEach((btn) => {
    const source = document.getElementById(btn.dataset.copy);
    btn.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(source.textContent);
        btn.textContent = "Copied";
      } catch (_) {
        // No clipboard access: select the text so Cmd+C works.
        const range = document.createRange();
        range.selectNodeContents(source);
        const selection = window.getSelection();
        selection.removeAllRanges();
        selection.addRange(range);
        btn.textContent = "Press Cmd+C";
      }
      setTimeout(() => { btn.textContent = "Copy"; }, 2500);
    });
  });

  // The lyrics demo.
  const demo = document.querySelector("[data-demo]");
  if (!demo) return;

  const view = demo.querySelector(".st-lyrics");
  const list = demo.querySelector(".lyrics");
  const buttons = [...list.querySelectorAll(".line")];
  const times = buttons.map((b) => Number(b.dataset.t));
  const total = Number(demo.dataset.total);
  const end = Number(demo.dataset.end);
  const first = times[0];
  const nowEl = demo.querySelector("[data-now]");
  const leftEl = demo.querySelector("[data-left]");
  const stampEl = demo.querySelector("[data-stamp]");
  const playBtn = demo.querySelector("[data-play]");
  const iconPlay = playBtn.querySelector(".i-play");
  const iconPause = playBtn.querySelector(".i-pause");
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

  let t = Number(demo.dataset.start);
  let current = -1;
  let playing = false;
  let userPaused = false;
  let visible = false;
  let timer = 0;
  let last = 0;

  const clock = (s) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, "0")}`;

  function indexAt(x) {
    let found = 0;
    times.forEach((start, i) => { if (start <= x) found = i; });
    return found;
  }

  function place() {
    const ratio = parseFloat(getComputedStyle(view).getPropertyValue("--focus-ratio")) || 0.34;
    const top = buttons[current].parentElement.offsetTop;
    list.style.setProperty("--shift", `${view.clientHeight * ratio - top}px`);
  }

  function render() {
    const i = indexAt(t);
    nowEl.textContent = clock(t);
    leftEl.textContent = `-${clock(total - t)}`;
    demo.style.setProperty("--p", ((t / total) * 100).toFixed(2));
    if (i === current) return;
    current = i;
    buttons.forEach((b, k) => {
      b.dataset.d = Math.abs(k - i);
      if (k === i) b.setAttribute("aria-current", "true"); else b.removeAttribute("aria-current");
    });
    stampEl.textContent = `${String(Math.floor(times[i] / 60)).padStart(2, "0")}:${String(times[i] % 60).padStart(2, "0")}`;
    place();
  }

  function tick() {
    const now = performance.now();
    t += Math.min((now - last) / 1000, 0.5);
    last = now;
    if (t >= end) t = first;
    render();
  }

  function setPlaying(on) {
    if (on === playing) return;
    playing = on;
    clearInterval(timer);
    if (on) {
      last = performance.now();
      timer = setInterval(tick, 200);
    }
    iconPlay.hidden = on;
    iconPause.hidden = !on;
    playBtn.setAttribute("aria-label", on ? "Pause demo" : "Play demo");
  }

  function sync() {
    setPlaying(visible && !document.hidden && !userPaused && !reduceMotion.matches);
  }

  function jumpTo(i) {
    t = times[Math.max(0, Math.min(times.length - 1, i))];
    render();
  }

  buttons.forEach((b, i) => b.addEventListener("click", () => jumpTo(i)));
  demo.querySelector("[data-prev]").addEventListener("click", () => jumpTo(current - 1));
  demo.querySelector("[data-next]").addEventListener("click", () => jumpTo(current + 1));
  playBtn.addEventListener("click", () => {
    userPaused = playing;
    setPlaying(!playing);
  });

  document.addEventListener("visibilitychange", sync);
  reduceMotion.addEventListener("change", sync);
  new IntersectionObserver((entries) => {
    visible = entries[entries.length - 1].isIntersecting;
    sync();
  }, { threshold: 0.35 }).observe(demo);
  new ResizeObserver(() => { if (current >= 0) place(); }).observe(view);

  // The lyrics bubble.
  const bubble = demo.querySelector("[data-bubble]");
  bubble.addEventListener("click", () => {
    const on = demo.dataset.lyrics !== "on";
    demo.dataset.lyrics = on ? "on" : "off";
    bubble.setAttribute("aria-pressed", String(on));
    bubble.setAttribute("aria-label", on ? "Lyrics are on. Turn lyrics off" : "Lyrics are off. Turn lyrics on");
    // The list had no size while hidden, so line it up again once it is back.
    if (on) requestAnimationFrame(() => { if (current >= 0) place(); });
  });

  render();
})();
