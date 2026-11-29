(() => {
  "use strict";

  const REPO = "markfoundry/tideline";
  const RELEASES = `https://github.com/${REPO}/releases`;
  const root = document.documentElement;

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

  // The macOS | Android switch. head-init.js already picked the tab before first paint.
  const tabs = [...document.querySelectorAll('[role="tab"]')];

  function selectTab(id, { focus = false, remember = false } = {}) {
    if (!tabs.some((t) => t.id === id)) return;
    root.dataset.tab = id;
    tabs.forEach((t) => {
      const on = t.id === id;
      t.setAttribute("aria-selected", String(on));
      t.tabIndex = on ? 0 : -1;
      if (on && focus) t.focus();
    });
    if (remember) history.replaceState(null, "", `#${id}`);
  }

  tabs.forEach((t, i) => {
    t.addEventListener("click", () => selectTab(t.id, { remember: true }));
    t.addEventListener("keydown", (e) => {
      const to = { ArrowRight: i + 1, ArrowLeft: i - 1, Home: 0, End: tabs.length - 1 }[e.key];
      if (to === undefined) return;
      e.preventDefault();
      selectTab(tabs[(to + tabs.length) % tabs.length].id, { focus: true, remember: true });
    });
  });
  window.addEventListener("hashchange", () => selectTab(location.hash.slice(1)));
  selectTab(root.dataset.tab || "mac");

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

  // The widget demo.
  const demo = document.querySelector("[data-demo]");
  if (!demo) return;

  const lines = [...demo.querySelectorAll(".line")];
  const times = lines.map((l) => Number(l.dataset.t));
  const total = Number(demo.dataset.total);
  const end = Number(demo.dataset.end);
  const first = times[0];
  const nowEl = demo.querySelector("[data-now]");
  const leftEl = demo.querySelector("[data-left]");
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

  function render() {
    const i = indexAt(t);
    nowEl.textContent = clock(t);
    leftEl.textContent = `-${clock(total - t)}`;
    demo.style.setProperty("--p", ((t / total) * 100).toFixed(2));
    if (i === current) return;
    if (current >= 0) lines[current].removeAttribute("aria-current");
    current = i;
    lines[i].setAttribute("aria-current", "true");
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

  // The lyrics bubble.
  const bubble = demo.querySelector("[data-bubble]");
  bubble.addEventListener("click", () => {
    const on = demo.dataset.lyrics !== "on";
    demo.dataset.lyrics = on ? "on" : "off";
    bubble.setAttribute("aria-pressed", String(on));
    bubble.setAttribute("aria-label", on ? "Lyrics are on. Turn lyrics off" : "Lyrics are off. Turn lyrics on");
  });

  render();
})();
