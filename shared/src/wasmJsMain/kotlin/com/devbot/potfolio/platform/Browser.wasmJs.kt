@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.platform

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function.
private fun hideLoaderJs(): Unit = js(
    "(function () { var l = document.getElementById('loader'); " +
        "if (l) { l.classList.add('done'); setTimeout(function () { l.remove(); }, 600); } " +
        "var c = document.getElementById('content'); " +
        "if (c) { c.setAttribute('aria-hidden', 'true'); c.inert = true; } })()",
)

private fun reducedMotionJs(): Boolean = js(
    "!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)",
)

internal actual fun hideHtmlLoader() = hideLoaderJs()

internal actual fun prefersReducedMotion(): Boolean = reducedMotionJs()

private fun loadThemeJs(): String? = js(
    "(function () { try { return localStorage.getItem('theme'); } catch (e) { return null; } })()",
)

// Also recolours the browser's toolbar (theme-color) to the sheet, as index.html does on load.
private fun saveThemeJs(theme: String): Unit = js(
    "(function () { try { localStorage.setItem('theme', theme); } catch (e) {} " +
        "document.documentElement.setAttribute('data-theme', theme); " +
        "var m = document.querySelector('meta[name=theme-color]'); " +
        "if (m) m.setAttribute('content', theme === 'dark' ? '#1E1F21' : '#F4F6F8'); })()",
)

internal actual fun loadThemePreference(): String? = loadThemeJs()

internal actual fun saveThemePreference(theme: String) = saveThemeJs(theme)
private fun loadLookJs(): String? = js(
    "(function () { try { return localStorage.getItem('look'); } catch (e) { return null; } })()",
)

private fun saveLookJs(look: String): Unit = js(
    "(function () { try { localStorage.setItem('look', look); } catch (e) {} " +
        "document.documentElement.setAttribute('data-look', look); })()",
)

internal actual fun loadLookPreference(): String? = loadLookJs()

internal actual fun saveLookPreference(look: String) = saveLookJs(look)

private fun primeSoundJs(): Unit = js(
    """(function () { try { var AC = window.AudioContext || window.webkitAudioContext; if (!AC) return; var c = window.__mangaAudio || (window.__mangaAudio = new AC()); if (c.state === 'suspended') c.resume(); } catch (e) {} })()""",
)

private fun playMangaEntranceJs(part: Int): Unit = js(
    """(function (part) { try {
  var AC = window.AudioContext || window.webkitAudioContext; if (!AC) return;
  var ctx = window.__mangaAudio || (window.__mangaAudio = new AC());
  if (ctx.state === 'suspended') ctx.resume();
  var t0 = ctx.currentTime + 0.02;
  var master = ctx.createGain(); master.gain.value = 0.32; master.connect(ctx.destination);
  var len = ctx.sampleRate, buf = ctx.createBuffer(1, len, ctx.sampleRate), d = buf.getChannelData(0);
  for (var i = 0; i < len; i++) d[i] = Math.random() * 2 - 1;
  function env(g, at, dur, peak, attack) {
    g.gain.setValueAtTime(0.0001, at);
    g.gain.exponentialRampToValueAtTime(peak, at + attack);
    g.gain.exponentialRampToValueAtTime(0.0001, at + dur);
  }
  function noise(at, dur, type, f0, f1, q, peak, attack) {
    var s = ctx.createBufferSource(); s.buffer = buf; s.loop = true;
    var f = ctx.createBiquadFilter(); f.type = type; f.Q.value = q;
    f.frequency.setValueAtTime(f0, at); f.frequency.exponentialRampToValueAtTime(f1, at + dur);
    var g = ctx.createGain(); env(g, at, dur, peak, attack);
    s.connect(f); f.connect(g); g.connect(master); s.start(at); s.stop(at + dur + 0.05);
  }
  function tone(at, dur, type, f0, f1, peak, attack, cutoff) {
    var o = ctx.createOscillator(); o.type = type;
    o.frequency.setValueAtTime(f0, at); o.frequency.exponentialRampToValueAtTime(f1, at + dur);
    var g = ctx.createGain(); env(g, at, dur, peak, attack);
    if (cutoff) { var f = ctx.createBiquadFilter(); f.type = 'lowpass'; f.frequency.value = cutoff; o.connect(f); f.connect(g); } else { o.connect(g); }
    g.connect(master); o.start(at); o.stop(at + dur + 0.05);
  }
  if (part === 1) {
    [0.10, 0.17, 0.24].forEach(function (s, i) {
      noise(t0 + s, 0.16, 'bandpass', 1600, 7500, 1.1, 0.9, 0.008);
      tone(t0 + s + 0.015, 0.4, 'triangle', 2300 + i * 350, 2150 + i * 350, 0.08, 0.004);
    });
    return;
  }
  tone(t0, 0.7, 'sine', 150, 36, 1.0, 0.004);
  noise(t0, 0.28, 'lowpass', 3000, 250, 0.7, 0.7, 0.002);
  for (var k = 0; k < 10; k++) noise(t0 + 0.03 + k * 0.021 + Math.random() * 0.01, 0.045, 'highpass', 3200, 2400, 0.7, 0.3, 0.002);
  noise(t0 + 0.25, 1.15, 'bandpass', 280, 2600, 0.8, 0.55, 0.18);
  tone(t0 + 0.15, 1.3, 'sawtooth', 55, 68, 0.16, 0.45, 400);
  tone(t0 + 0.39, 1.0, 'sine', 880, 1320, 0.14, 0.015);
  tone(t0 + 0.41, 1.0, 'sine', 1320, 1980, 0.08, 0.015);
  noise(t0 + 0.82, 1.05, 'bandpass', 220, 5200, 0.9, 0.5, 0.95);
  tone(t0 + 1.87, 0.9, 'sine', 95, 38, 0.85, 0.004);
  noise(t0 + 1.87, 0.45, 'lowpass', 4200, 380, 0.7, 0.45, 0.002);
} catch (e) {} })(part)""",
)

internal actual fun primeSound() = primeSoundJs()

internal actual fun playMangaEntrance(part: Int) = playMangaEntranceJs(part)

private fun downloadFileJs(url: String, fileName: String): Unit = js(
    "(function () { var a = document.createElement('a'); a.href = url; a.download = fileName; " +
        "document.body.appendChild(a); a.click(); a.remove(); })()",
)

internal actual fun downloadFile(url: String, fileName: String) = downloadFileJs(url, fileName)
