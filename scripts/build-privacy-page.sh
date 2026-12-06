#!/usr/bin/env bash
# Builds site/privacy/index.html from docs/play/privacy-policy.md (needs pandoc).
# Refuses to build while the policy still holds a placeholder.
set -euo pipefail
cd "$(dirname "$0")/.."
src=docs/play/privacy-policy.md
out=site/privacy/index.html
if grep -nE '\[(owner|date|contact|app name|verify|developer)[^]]*\]' "$src"; then
  echo "The policy still has placeholders (listed above). Fill them in first." >&2
  exit 1
fi
body=$(pandoc -f gfm+hard_line_breaks -t html5 --wrap=none "$src" | awk 'NR == 1 && /^<h1/ { next } { print }')
mkdir -p "$(dirname "$out")"
cat > "$out" <<HTML
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>Privacy policy: Tideline</title>
<meta name="description" content="What Tideline reads, what leaves your phone, what stays on it, and how to remove it.">
<meta name="color-scheme" content="light dark">
<meta name="theme-color" content="#eaf1ef" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#0e0a24" media="(prefers-color-scheme: dark)">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src 'self'; font-src 'self'; style-src 'self'; base-uri 'none'; form-action 'none'">
<link rel="canonical" href="https://markfoundry.github.io/tideline/privacy/">
<link rel="icon" href="../favicon.svg" type="image/svg+xml">
<link rel="stylesheet" href="../style.css">
<link rel="stylesheet" href="policy.css">
</head>
<body class="policy-page">
<a class="skip" href="#main">Skip to content</a>
<header class="nav">
  <div class="wrap nav-row">
    <a class="brand" href="../"><img class="mark" src="../favicon.svg" width="32" height="32" alt=""><span translate="no">Tideline</span></a>
    <nav class="nav-links" aria-label="Main"><a class="nl" href="../">Back to the site</a></nav>
  </div>
</header>
<main id="main">
<div class="wrap">
<article class="doc">
<h1>Privacy policy</h1>
$body
</article>
</div>
</main>
<footer class="foot">
  <div class="wrap foot-row">
    <div>
      <p class="foot-line"><strong>Source available. Not in an app store.</strong></p>
      <p>Tideline is an independent project and is not affiliated with or endorsed by Spotify.</p>
    </div>
    <p class="foot-links"><a href="https://github.com/markfoundry/tideline">Source on GitHub</a> <a href="https://github.com/markfoundry/tideline/issues">Issues</a> <a href="../">Home</a></p>
  </div>
</footer>
</body>
</html>
HTML
echo "wrote $out"
