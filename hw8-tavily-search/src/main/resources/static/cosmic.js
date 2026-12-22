(() => {
  'use strict';

  const MULTILINGUAL_TOKENS = [
    '梗圖', '迷因', '線索', '語意', '重排', '政大', '蛤?', '原圖', '同齡人', '星圖', '探測', '關鍵字', '神經', '向量',
    'MEME', 'CLUE', 'NEURAL', 'ORBIT', 'BFS', 'RANK', 'IDF', 'RRF', 'NODE', 'FINE', 'DOGE', 'CORE', 'QUERY', 'SYNAPSE',
    'ミーム', '検索', '星図', '画像', '記憶', '探索', '言語', '信号',
    '밈', '검색', '신경망', '단서', '우주', '이미지',
    'Λόγος', 'Σ(w·c)', 'λ·K', 'μ·V', 'Ω', 'Φ', 'Δ', 'α',
    'Поиск', 'Узел', 'Образ', 'Звезда',
    'رمز', 'بحث', 'نجم', 'شبكة',
    'Veritas', 'Imago', 'Lumen', 'Clavis', 'Netz', 'Étoile'
  ];

  // 四個子分頁以緊密曲面光學玻璃環形式沿傾斜黃道面自然包圍 3D 神經行星（無人工外環線）
  const SATELLITES_DEF = [
    {
      id: 'search',
      code: 'HW8 · BASELINE',
      urlLabel: '/search',
      title: '全網主搜尋',
      sub: 'Tavily 即時全網線索探測',
      href: '/search',
      color: '#5ce1e6',
      rgb: [0.36, 0.88, 0.90],
      glow: 'rgba(92, 225, 230, 0.5)',
      baseAngle: -Math.PI * 0.25,
      elevY: 0.14,
      previewHtml: `
        <div class="mini-search-input"><span>白貓 蛤 梗圖…</span><span class="mini-search-btn"></span></div>
        <div class="mini-res-row"><span></span><span style="width:94%"></span></div>
        <div class="mini-res-row"><span style="width:58%"></span><span style="width:82%"></span></div>`
    },
    {
      id: 'images',
      code: 'STAGE 3 · RRF',
      urlLabel: '/images',
      title: '圖片重排',
      sub: 'P+0.5·min(T,V) 證據重排梗圖',
      href: '/images',
      color: '#c084fc',
      rgb: [0.75, 0.52, 0.99],
      glow: 'rgba(192, 132, 252, 0.52)',
      baseAngle: Math.PI * 0.25,
      elevY: -0.08,
      previewHtml: `
        <div class="mini-img-grid">
          <div class="mini-img-tile" data-rank="#1"></div>
          <div class="mini-img-tile" data-rank="#2"></div>
          <div class="mini-img-tile" data-rank="#3"></div>
        </div>`
    },
    {
      id: 'sites',
      code: 'STAGE 2·3 · BFS',
      urlLabel: '/sites',
      title: '網站排名',
      sub: 'BFS 逐層探索樹與 SiteScore',
      href: '/sites',
      color: '#60a5fa',
      rgb: [0.38, 0.65, 0.98],
      glow: 'rgba(96, 165, 250, 0.5)',
      baseAngle: Math.PI * 0.75,
      elevY: -0.14,
      previewHtml: `
        <svg class="mini-bfs-svg" viewBox="0 0 140 42" xmlns="http://www.w3.org/2000/svg">
          <g stroke="rgba(96,165,250,0.55)" stroke-width="1.1" fill="none">
            <path d="M70 8 L32 23 M70 8 L70 23 M70 8 L108 23 M32 23 L18 36 M32 23 L46 36 M108 23 L96 36 M108 23 L122 36"/>
          </g>
          <circle cx="70" cy="8" r="3.6" fill="#93c5fd"/>
          <circle cx="32" cy="23" r="2.6" fill="#60a5fa"/>
          <circle cx="70" cy="23" r="2.6" fill="#60a5fa"/>
          <circle cx="108" cy="23" r="2.6" fill="#60a5fa"/>
          <circle cx="18" cy="36" r="2" fill="#38bdf8"/>
          <circle cx="46" cy="36" r="2" fill="#38bdf8"/>
          <circle cx="96" cy="36" r="2" fill="#38bdf8"/>
          <circle cx="122" cy="36" r="2" fill="#38bdf8"/>
        </svg>`
    },
    {
      id: 'pages',
      code: 'STAGE 1·3 · COUNT',
      urlLabel: '/pages',
      title: '網頁排名',
      sub: '真實網頁抓取與關鍵字計數',
      href: '/pages',
      color: '#fbbf24',
      rgb: [0.98, 0.75, 0.14],
      glow: 'rgba(251, 191, 36, 0.5)',
      baseAngle: Math.PI * 1.25,
      elevY: 0.08,
      previewHtml: `
        <div class="mini-rank-row"><span>#1</span><span class="mini-rank-bar"><i style="width:92%"></i></span><span>14.4</span></div>
        <div class="mini-rank-row"><span>#2</span><span class="mini-rank-bar"><i style="width:68%"></i></span><span>9.6</span></div>
        <div class="mini-rank-row"><span>#3</span><span class="mini-rank-bar"><i style="width:41%"></i></span><span>5.2</span></div>`
    }
  ];

  // 全站跨子分頁「最近搜尋關鍵字」唯一去重儲存（不同子網頁輸入同名關鍵字僅計算一次，供 3D 神經網絡球隨機排列展示）
  const RECENT_KW_KEY = 'md_recent_keywords_v1';
  const MAX_RECENT_KW = 24;

  function loadRecentKeywords() {
    try {
      const raw = localStorage.getItem(RECENT_KW_KEY);
      if (!raw) return [];
      const arr = JSON.parse(raw);
      if (!Array.isArray(arr)) return [];
      const seen = new Set();
      const out = [];
      for (const item of arr) {
        const clean = String(item || '').trim();
        if (!clean || clean.length > 22) continue;
        const norm = clean.toLowerCase();
        if (seen.has(norm)) continue;
        seen.add(norm);
        out.push(clean);
      }
      return out.slice(0, MAX_RECENT_KW);
    } catch (_) {
      return [];
    }
  }

  function containsEmojiGlyph(str) {
    if (!str) return false;
    try {
      return /\p{Extended_Pictographic}/u.test(str);
    } catch (_) {
      return /[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF]/.test(str);
    }
  }

  function looksLikeKaomoji(str) {
    if (!str) return false;
    return /[ωдД皿益ಥ╥πಠ눈¬╬╯┻┬ツᴥﻌع∀▽△≧≦◕✿✧♥♡ΣΦ⊙°・•ﾟ´¯﹏‿︶︿ヮ〇ェっづつงฅლ╹◡]/.test(str)
      || /(?:^|\s)(?:QAQ|QQ|orz|OTZ|OTL|XD+|uwu|OwO|T_T|T\^T|;_;|O_O|-_-|\^_\^|>_<|<3|:[DP()3O])(?:\s|$)/i.test(str);
  }

  function extractSearchTerms(rawQ, rawKeywords) {
    const out = [];
    const pushClean = (s) => {
      const trimmed = String(s || '').trim();
      const t = looksLikeKaomoji(trimmed) ? trimmed : trimmed.replace(/^["'「『（(]+|["'」』）)]+$/g, '');
      if (!t || t.length > 20) return;
      if (t.length < 2 && !containsEmojiGlyph(t)) return;
      if (/^https?:\/\//i.test(t)) return;
      out.push(t);
    };
    if (rawQ && String(rawQ).trim()) {
      const q = String(rawQ).trim();
      if (looksLikeKaomoji(q) && q.length <= 20) {
        pushClean(q);
      } else {
        const parts = q.split(/[\s,，、;；/|]+/).filter(Boolean);
        if (parts.length === 1) {
          pushClean(parts[0]);
        } else {
          if (q.length <= 12) pushClean(q);
          parts.forEach(pushClean);
        }
      }
    }
    if (rawKeywords && String(rawKeywords).trim()) {
      String(rawKeywords).split(/[,，、;\n]+/).forEach(seg => {
        const term = seg.split(':')[0];
        pushClean(term);
      });
    }
    return out;
  }

  function recordRecentKeywords(rawQ, rawKeywords) {
    const incoming = extractSearchTerms(rawQ, rawKeywords);
    if (!incoming.length) return loadRecentKeywords();
    const existing = loadRecentKeywords();
    const seen = new Set();
    const merged = [];
    for (const term of incoming) {
      const norm = term.toLowerCase();
      if (seen.has(norm)) continue;
      seen.add(norm);
      merged.push(term);
    }
    for (const term of existing) {
      const norm = term.toLowerCase();
      if (seen.has(norm)) continue;
      seen.add(norm);
      merged.push(term);
    }
    const capped = merged.slice(0, MAX_RECENT_KW);
    try { localStorage.setItem(RECENT_KW_KEY, JSON.stringify(capped)); } catch (_) {}
    return capped;
  }

  const CIPHER_GLYPHS = '01ΛΩΔΦΣΞЖΨ#/%*+';

  /** DSH 風格字元解密收斂動畫（安全保留元素內部子標籤如 <span>） */
  function cipherReveal(el, durationMs = 560) {
    if (!el) return;
    const textNodes = [];
    const walk = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
    let node;
    while ((node = walk.nextNode())) {
      if (node.nodeValue && node.nodeValue.trim().length > 0) {
        textNodes.push({ node, original: node.nodeValue });
      }
    }
    if (!textNodes.length) return;
    const start = performance.now();
    function tick(now) {
      const p = Math.min(1, (now - start) / durationMs);
      for (const item of textNodes) {
        const orig = item.original;
        const locked = Math.floor(p * orig.length);
        let out = '';
        for (let i = 0; i < orig.length; i++) {
          const ch = orig[i];
          if (i < locked || /\s/.test(ch)) {
            out += ch;
          } else {
            out += CIPHER_GLYPHS[Math.floor(Math.random() * CIPHER_GLYPHS.length)];
          }
        }
        item.node.nodeValue = out;
      }
      if (p < 1) requestAnimationFrame(tick);
      else textNodes.forEach(item => { item.node.nodeValue = item.original; });
    }
    requestAnimationFrame(tick);
  }

  /** 依文字語言自動選用專屬 3D 球面字體（英文用 Orbitron、希臘數學用斜體明體、中日韓與 Emoji 跨 Chrome/Safari 適配） */
  function fontForToken(token, sizePx, bold) {
    if (containsEmojiGlyph(token)) {
      return `${bold ? '700 ' : '600 '}${(sizePx * 1.05).toFixed(1)}px "Apple Color Emoji","Segoe UI Emoji","Noto Color Emoji","Noto Sans TC",sans-serif`;
    }
    if (/^[A-Za-z0-9._-]+$/.test(token)) {
      return `${bold ? '700 ' : '500 '}${(sizePx * 0.92).toFixed(1)}px "Orbitron","Segoe UI",sans-serif`;
    }
    if (/[ΛΩΦΔΣλμα]/.test(token)) {
      return `italic ${bold ? '700 ' : '600 '}${(sizePx * 1.04).toFixed(1)}px "Noto Serif TC",Georgia,serif`;
    }
    return `${bold ? '700 ' : '600 '}${sizePx.toFixed(1)}px "Noto Serif TC","Noto Sans TC",serif`;
  }

  function currentQueryParam() {
    const inp = document.querySelector('input[name="q"]');
    if (inp && inp.value && inp.value.trim()) return inp.value.trim();
    return (document.body.dataset.query || '').trim();
  }

  function buildTargetHref(baseHref) {
    const q = currentQueryParam();
    if (!q) return baseHref;
    const sep = baseHref.includes('?') ? '&' : '?';
    return baseHref + sep + 'q=' + encodeURIComponent(q);
  }

  const PAGE_TRANSITION_KEY = 'md_page_transition';
  const activeCosmosInstances = new Set();
  let activePageTransition = false;

  function prefersReducedMotion() {
    try {
      return !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);
    } catch (_) {
      return false;
    }
  }

  function shortestAngleDelta(fromRad, toRad) {
    let diff = (toRad - fromRad) % (Math.PI * 2);
    if (diff > Math.PI) diff -= Math.PI * 2;
    if (diff < -Math.PI) diff += Math.PI * 2;
    return diff;
  }

  function clearPageTransitionState() {
    activePageTransition = false;
    document.body.classList.remove('spatial-leaving-to-subpage', 'spatial-leaving-to-hub');
    document.documentElement.classList.remove(
      'spatial-enter-subpage', 'spatial-enter-subpage-go',
      'spatial-enter-hub', 'spatial-enter-hub-go'
    );
    document.querySelectorAll('.spatial-zoom-window, .spatial-pullback-frame').forEach(el => el.remove());
    document.querySelectorAll('.sat-page-card, .horizon-sat-card').forEach(el => {
      el.style.visibility = '';
    });
    const warp = document.getElementById('warp-transition');
    if (warp) warp.classList.remove('active');
    activeCosmosInstances.forEach(inst => {
      if (typeof inst.resetTransitionLock === 'function') inst.resetTransitionLock();
    });
  }
  window.addEventListener('pageshow', clearPageTransitionState);

  function saveTransitionHandoff(payload) {
    try {
      sessionStorage.setItem(PAGE_TRANSITION_KEY, JSON.stringify({ ...payload, ts: Date.now() }));
    } catch (_) {}
  }

  function launchFullscreenZoomWindow(cardEl, def, targetUrl) {
    const vw = Math.max(1, window.innerWidth);
    const vh = Math.max(1, window.innerHeight);
    const rect = cardEl ? cardEl.getBoundingClientRect() : null;
    const validRect = rect && rect.width > 30 && rect.height > 20;
    const startW = validRect ? rect.width : Math.min(400, vw * 0.72);
    const startH = validRect ? rect.height : Math.min(250, vh * 0.36);
    const startL = validRect ? rect.left : (vw - startW) * 0.5;
    const startT = validRect ? rect.top : (vh - startH) * 0.5;

    const portal = document.createElement('div');
    portal.className = 'spatial-zoom-window';
    portal.style.setProperty('--zoom-color', def.color || '#5ce1e6');
    portal.style.setProperty('--zoom-glow', def.glow || 'rgba(92, 225, 230, 0.5)');
    portal.style.left = `${startL.toFixed(1)}px`;
    portal.style.top = `${startT.toFixed(1)}px`;
    portal.style.width = `${startW.toFixed(1)}px`;
    portal.style.height = `${startH.toFixed(1)}px`;
    portal.innerHTML = `
      <div class="spatial-zoom-inner">
        <div class="sat-page-bar">
          <span class="sat-dots"><i></i><i></i><i></i></span>
          <span class="sat-url-pill">${def.urlLabel}</span>
        </div>
        <div class="sat-page-body">
          <div class="sat-page-head"><span class="sat-page-title">${def.title}</span></div>
          <div class="sat-page-desc">${def.sub}</div>
          <div class="sat-preview">${def.previewHtml || ''}</div>
        </div>
      </div>
      <div class="spatial-zoom-hud">
        <div class="spatial-zoom-hud-code">${def.code || def.urlLabel}</div>
        <div class="spatial-zoom-hud-title">${def.title}</div>
      </div>`;

    document.body.appendChild(portal);
    if (cardEl) cardEl.style.visibility = 'hidden';

    // 第一幀：微幅蓄力彈壓＋玻璃光斑斜向掃過
    requestAnimationFrame(() => {
      portal.classList.add('is-primed');
      setTimeout(() => {
        document.body.classList.add('spatial-leaving-to-subpage');
        portal.classList.add('is-expanding');
        portal.style.left = '0px';
        portal.style.top = '0px';
        portal.style.width = `${window.innerWidth}px`;
        portal.style.height = `${window.innerHeight}px`;
      }, 65);
    });

    saveTransitionHandoff({ type: 'to-subpage', satId: def.id, color: def.color });
    setTimeout(() => {
      window.location.href = targetUrl;
    }, 500);
  }

  function spatialNavigateToHub(baseHref, fromPageId) {
    if (activePageTransition) return;
    activePageTransition = true;
    const fromId = fromPageId || (document.body.dataset.page || '');
    const fromDef = SATELLITES_DEF.find(s => s.id === fromId);
    saveTransitionHandoff({ type: 'to-hub', fromSatId: fromId, color: fromDef ? fromDef.color : '#5ce1e6' });
    if (prefersReducedMotion()) {
      warpNavigate(baseHref, 'hub', false);
      return;
    }
    const frame = document.createElement('div');
    frame.className = 'spatial-pullback-frame';
    document.body.appendChild(frame);
    requestAnimationFrame(() => {
      document.body.classList.add('spatial-leaving-to-hub');
      frame.classList.add('is-shrinking');
    });
    setTimeout(() => {
      window.location.href = baseHref;
    }, 480);
  }

  function warpNavigate(baseHref, satId, preserveQuery = true) {
    if (activePageTransition && satId !== 'hub') return;
    const target = preserveQuery ? buildTargetHref(baseHref) : baseHref;
    if (satId === 'hub' && document.body.dataset.page && document.body.dataset.page !== 'hub') {
      spatialNavigateToHub(target, document.body.dataset.page);
      return;
    }
    const warp = document.getElementById('warp-transition');
    if (warp) {
      warp.classList.add('active');
      setTimeout(() => { window.location.href = target; }, 290);
    } else {
      window.location.href = target;
    }
  }

  /* =====================================================================
     精簡 4x4 3D 矩陣工具（供 WebGL Shader 與 3D 文字／頁面卡片完全同步投影）
     ===================================================================== */
  function mat4Perspective(fovRad, aspect, near, far) {
    const f = 1.0 / Math.tan(fovRad * 0.5);
    const nf = 1.0 / (near - far);
    return new Float32Array([
      f / aspect, 0, 0, 0,
      0, f, 0, 0,
      0, 0, (far + near) * nf, -1,
      0, 0, 2 * far * near * nf, 0
    ]);
  }

  function mat4Mul(a, b) {
    const o = new Float32Array(16);
    for (let c = 0; c < 4; c++) {
      for (let r = 0; r < 4; r++) {
        o[c * 4 + r] =
          a[0 * 4 + r] * b[c * 4 + 0] +
          a[1 * 4 + r] * b[c * 4 + 1] +
          a[2 * 4 + r] * b[c * 4 + 2] +
          a[3 * 4 + r] * b[c * 4 + 3];
      }
    }
    return o;
  }

  function mat4Translate(x, y, z) {
    return new Float32Array([
      1, 0, 0, 0,
      0, 1, 0, 0,
      0, 0, 1, 0,
      x, y, z, 1
    ]);
  }

  function mat4RotX(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Float32Array([
      1, 0, 0, 0,
      0, c, s, 0,
      0, -s, c, 0,
      0, 0, 0, 1
    ]);
  }

  function mat4RotY(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Float32Array([
      c, 0, -s, 0,
      0, 1, 0, 0,
      s, 0, c, 0,
      0, 0, 0, 1
    ]);
  }

  function mat4RotZ(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Float32Array([
      c, s, 0, 0,
      -s, c, 0, 0,
      0, 0, 1, 0,
      0, 0, 0, 1
    ]);
  }

  function mat4TransformVec3(m, x, y, z) {
    return {
      x: m[0] * x + m[4] * y + m[8] * z + m[12],
      y: m[1] * x + m[5] * y + m[9] * z + m[13],
      z: m[2] * x + m[6] * y + m[10] * z + m[14],
      w: m[3] * x + m[7] * y + m[11] * z + m[15]
    };
  }

  /* =====================================================================
     1. 寫實天文深空星空背景引擎（恆星色溫、一等星繞射星芒、銀河星雲、3D 超空間隧道）
     ===================================================================== */
  function createStarfield(canvas, opts = {}) {
    if (!canvas) return null;
    const ctx = canvas.getContext('2d');
    let w = 0, h = 0, dpr = Math.min(window.devicePixelRatio || 1, 2);
    const count = opts.count || 240;
    const stars = [];
    const meteors = [];
    let warpSpeed = 0;
    let running = true;

    function resize() {
      w = Math.max(1, canvas.clientWidth || window.innerWidth);
      h = Math.max(1, canvas.clientHeight || window.innerHeight);
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.floor(w * dpr);
      canvas.height = Math.floor(h * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }

    function seed() {
      stars.length = 0;
      const spectral = ['#cadfff', '#e4f0ff', '#ffffff', '#fff5e0', '#ffd8b0', '#b4d6ff'];
      for (let i = 0; i < count; i++) {
        const bright = i < 14;
        stars.push({
          x: (Math.random() - 0.5) * 2,
          y: (Math.random() - 0.5) * 2,
          z: Math.random() * 1.4 + 0.15,
          size: bright ? (1.45 + Math.random() * 0.9) : (0.3 + Math.random() * 1.05),
          bright,
          phase: Math.random() * Math.PI * 2,
          twinkle: Math.random() * 1.4 + 0.45,
          color: spectral[i % spectral.length]
        });
      }
    }

    function spawnMeteor() {
      if (meteors.length > 1 || warpSpeed > 0.2) return;
      meteors.push({
        x: Math.random() * w * 0.8 + w * 0.1,
        y: Math.random() * h * 0.32,
        vx: (Math.random() * 6 + 7) * (Math.random() > 0.5 ? 1 : -1),
        vy: Math.random() * 3.2 + 3.2,
        life: 0,
        maxLife: 32 + Math.random() * 18
      });
    }

    resize();
    seed();
    window.addEventListener('resize', resize);

    let last = performance.now();
    function frame(now) {
      if (!running) return;
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;

      ctx.clearRect(0, 0, w, h);
      const cx = (opts.originX != null ? opts.originX : 0.5) * w;
      const cy = (opts.originY != null ? opts.originY : 0.5) * h;

      if (warpSpeed <= 0.05) {
        const neb1 = ctx.createRadialGradient(w * 0.22, h * 0.28, 10, w * 0.22, h * 0.28, w * 0.42);
        neb1.addColorStop(0, 'rgba(62, 106, 186, 0.09)');
        neb1.addColorStop(1, 'rgba(4, 7, 20, 0)');
        ctx.fillStyle = neb1;
        ctx.fillRect(0, 0, w, h);

        const neb2 = ctx.createRadialGradient(w * 0.78, h * 0.62, 10, w * 0.78, h * 0.62, w * 0.38);
        neb2.addColorStop(0, 'rgba(116, 72, 178, 0.075)');
        neb2.addColorStop(1, 'rgba(4, 7, 20, 0)');
        ctx.fillStyle = neb2;
        ctx.fillRect(0, 0, w, h);
      }

      for (let i = 0; i < stars.length; i++) {
        const s = stars[i];
        if (warpSpeed > 0.01) {
          const prevZ = s.z;
          s.z -= dt * (0.55 + warpSpeed * 2.8);
          if (s.z <= 0.03) {
            s.x = (Math.random() - 0.5) * 2;
            s.y = (Math.random() - 0.5) * 2;
            s.z = 1.45;
            continue;
          }
          const x1 = cx + (s.x / prevZ) * w * 0.48;
          const y1 = cy + (s.y / prevZ) * h * 0.48;
          const x2 = cx + (s.x / s.z) * w * 0.48;
          const y2 = cy + (s.y / s.z) * h * 0.48;
          const alpha = Math.min(1, (1.5 - s.z) * 0.95);
          ctx.strokeStyle = `rgba(182, 236, 255, ${alpha.toFixed(2)})`;
          ctx.lineWidth = Math.max(0.8, (1.5 - s.z) * 2.1);
          ctx.beginPath();
          ctx.moveTo(x1, y1);
          ctx.lineTo(x2, y2);
          ctx.stroke();
        } else {
          const sx = (s.x * 0.5 + 0.5) * w;
          const sy = (s.y * 0.5 + 0.5) * h;
          const tw = 0.52 + 0.48 * Math.sin(now * 0.001 * s.twinkle + s.phase);
          if (s.bright) {
            const halo = ctx.createRadialGradient(sx, sy, 0, sx, sy, s.size * 5.2);
            halo.addColorStop(0, s.color);
            halo.addColorStop(0.28, 'rgba(180, 224, 255, 0.35)');
            halo.addColorStop(1, 'rgba(180, 224, 255, 0)');
            ctx.globalAlpha = tw * 0.85;
            ctx.fillStyle = halo;
            ctx.beginPath();
            ctx.arc(sx, sy, s.size * 5.2, 0, Math.PI * 2);
            ctx.fill();

            ctx.strokeStyle = s.color;
            ctx.globalAlpha = tw * 0.42;
            ctx.lineWidth = 0.7;
            const spike = s.size * 5.5;
            ctx.beginPath();
            ctx.moveTo(sx - spike, sy); ctx.lineTo(sx + spike, sy);
            ctx.moveTo(sx, sy - spike); ctx.lineTo(sx, sy + spike);
            ctx.stroke();
          }
          ctx.globalAlpha = tw * 0.9;
          ctx.fillStyle = s.color;
          ctx.beginPath();
          ctx.arc(sx, sy, s.size, 0, Math.PI * 2);
          ctx.fill();
        }
      }
      ctx.globalAlpha = 1;

      if (Math.random() < dt * 0.16) spawnMeteor();
      for (let i = meteors.length - 1; i >= 0; i--) {
        const m = meteors[i];
        m.x += m.vx;
        m.y += m.vy;
        m.life++;
        const p = 1 - m.life / m.maxLife;
        if (p <= 0) { meteors.splice(i, 1); continue; }
        const grad = ctx.createLinearGradient(m.x, m.y, m.x - m.vx * 9, m.y - m.vy * 9);
        grad.addColorStop(0, `rgba(235, 248, 255, ${(p * 0.92).toFixed(2)})`);
        grad.addColorStop(1, 'rgba(120, 210, 255, 0)');
        ctx.strokeStyle = grad;
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        ctx.moveTo(m.x, m.y);
        ctx.lineTo(m.x - m.vx * 9, m.y - m.vy * 9);
        ctx.stroke();
      }

      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);

    return {
      setWarp(v) { warpSpeed = v; },
      setOrigin(ox, oy) { opts.originX = ox; opts.originY = oy; },
      stop() { running = false; window.removeEventListener('resize', resize); }
    };
  }

  /* =====================================================================
     2. 純原生 WebGL GLSL 真 3D 寫實行星神經網絡引擎
        - Shader 1: 逐像素寫實行星（3D FBM 大陸/雲層/海洋反光/夜間神經城市光網/明暗交界）
        - Shader 2: 外球殼 3D 體積 Fresnel 大氣層散射
        - Shader 3: 3D 曲率神經突觸弧線與 GPU 流動光纖脈衝（硬體 Depth Test 遮擋）
        - Shader 4: 1400 顆 3D 行星塵埃光環 + 3D 神經節點 + 3D 視差深空星場
        - 同步層: 同 MVP 矩陣的高清多語變換文字層 + 真前後物理遮擋的 3D 透視玻璃子分頁
     ===================================================================== */
  const GL_PLANET_VS = `
    attribute vec3 aPos;
    uniform mat4 uProj;
    uniform mat4 uModelView;
    varying vec3 vObjNormal;
    varying vec3 vViewPos;
    varying vec3 vViewNormal;
    varying vec3 vLightObj;
    void main() {
      vObjNormal = normalize(aPos);
      vec4 vp = uModelView * vec4(aPos, 1.0);
      vViewPos = vp.xyz;
      vViewNormal = normalize((uModelView * vec4(aPos, 0.0)).xyz);
      vec3 lightView = normalize(vec3(-0.68, 0.48, 0.56));
      vLightObj = normalize((vec4(lightView, 0.0) * uModelView).xyz);
      gl_Position = uProj * vp;
    }
  `;

  const GL_PLANET_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform float uTime;
    varying vec3 vObjNormal;
    varying vec3 vViewPos;
    varying vec3 vViewNormal;
    varying vec3 vLightObj;

    float hash3(vec3 p) {
      p = fract(p * 0.3183099 + vec3(0.11, 0.17, 0.23));
      p *= 17.0;
      return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
    }

    float noise3(vec3 p) {
      vec3 i = floor(p);
      vec3 f = fract(p);
      f = f * f * (3.0 - 2.0 * f);
      float n000 = hash3(i + vec3(0.0,0.0,0.0));
      float n100 = hash3(i + vec3(1.0,0.0,0.0));
      float n010 = hash3(i + vec3(0.0,1.0,0.0));
      float n110 = hash3(i + vec3(1.0,1.0,0.0));
      float n001 = hash3(i + vec3(0.0,0.0,1.0));
      float n101 = hash3(i + vec3(1.0,0.0,1.0));
      float n011 = hash3(i + vec3(0.0,1.0,1.0));
      float n111 = hash3(i + vec3(1.0,1.0,1.0));
      float nx00 = mix(n000, n100, f.x);
      float nx10 = mix(n010, n110, f.x);
      float nx01 = mix(n001, n101, f.x);
      float nx11 = mix(n011, n111, f.x);
      float nxy0 = mix(nx00, nx10, f.y);
      float nxy1 = mix(nx01, nx11, f.y);
      return mix(nxy0, nxy1, f.z);
    }

    float fbm(vec3 p) {
      float v = 0.0;
      float a = 0.5;
      for (int i = 0; i < 4; i++) {
        v += a * noise3(p);
        p = p * 2.05 + vec3(1.7, 9.2, 3.4);
        a *= 0.5;
      }
      return v;
    }

    // 科氏力分層氣流 + 域扭曲渦旋流體雲場（赤道信風與中緯度噴射氣流差速剪切流動）
    float fluidCloudField(vec3 dir, float t) {
      float lat = dir.y;
      float zonalRate = 0.055 + sin(lat * 4.8) * 0.042 + cos(lat * 2.4) * 0.022;
      float ang = t * zonalRate;
      float ca = cos(ang), sa = sin(ang);
      vec3 flowP = vec3(ca * dir.x - sa * dir.z, dir.y, sa * dir.x + ca * dir.z);

      // 雙層流體域扭曲（模擬氣旋渦旋與高空卷雲絲帶）
      vec3 q = vec3(
        fbm(flowP * 2.35 + vec3(0.0, t * 0.035, 1.3)),
        fbm(flowP * 2.35 + vec3(4.1, -t * 0.028, 2.7)),
        fbm(flowP * 2.35 + vec3(-2.6, 1.9, t * 0.032))
      );
      float swirl = fbm(flowP * 4.4 + (q - 0.5) * 2.15 + vec3(t * 0.04, 0.0, -t * 0.03));
      float cirrus = fbm(flowP * 7.8 + (q - 0.5) * 2.9 + vec3(0.0, t * 0.06, 0.0));
      return mix(swirl, cirrus, 0.34);
    }

    void main() {
      vec3 N = normalize(vViewNormal);
      vec3 V = normalize(-vViewPos);
      vec3 L = normalize(vec3(-0.68, 0.48, 0.56));
      vec3 objN = normalize(vObjNormal);
      vec3 lightObj = normalize(vLightObj);

      // 3D 程序化大陸板塊與海岸細節
      float cont = fbm(objN * 3.1);
      float ridge = fbm(objN * 7.4);
      float landMask = smoothstep(0.49, 0.575, cont);

      // 流動科氏力雲層 + 雲頂立體受光 + 雲層投射至地表的實體陰影
      float cloudRaw = fluidCloudField(objN, uTime * 1.45);
      float cloudMask = smoothstep(0.47, 0.74, cloudRaw) * 0.78;
      vec3 shadowSampleDir = normalize(objN + lightObj * 0.032);
      float cloudShadowRaw = fluidCloudField(shadowSampleDir, uTime * 1.45);
      float cloudShadow = smoothstep(0.47, 0.74, cloudShadowRaw) * 0.60;
      // 雲頂凹凸受光（向陽側雲脊更明亮，背陽側帶柔和藍灰雲影）
      float cloudSelfLit = clamp(0.72 + (cloudRaw - cloudShadowRaw) * 3.1, 0.28, 1.42);

      // 寫實深海與星際大陸色澤（含海岸淺水與高原微差）
      vec3 oceanCol = mix(vec3(0.024, 0.095, 0.235), vec3(0.045, 0.165, 0.335), smoothstep(0.36, 0.49, cont));
      vec3 landCol = mix(vec3(0.072, 0.185, 0.315), vec3(0.145, 0.265, 0.395), smoothstep(0.42, 0.78, ridge));
      vec3 albedo = mix(oceanCol, landCol, landMask);

      // 物理日夜光照 + 晨昏線瑞利散射（日落暖金橘紅折射帶）
      float ndotl = dot(N, L);
      float diff = smoothstep(-0.18, 0.92, ndotl);
      float twArg = (ndotl - 0.015) / 0.185;
      float twilight = exp(-twArg * twArg);
      vec3 H = normalize(L + V);
      float ndotv = clamp(dot(N, V), 0.0, 1.0);
      float spec = pow(max(dot(N, H), 0.0), 48.0) * (1.0 - landMask * 0.85) * (1.0 - cloudMask * 0.92) * max(ndotl, 0.0);

      // 地表受雲影遮蔽 + 晨昏暖色餘暉（收斂過濃橘紅，保留優雅物理日落光帶）
      float groundLight = (0.12 + 1.18 * diff * (1.0 - cloudShadow));
      vec3 sunsetTint = vec3(1.0, 0.54, 0.26) * twilight * 0.22;
      vec3 dayColor = albedo * groundLight + sunsetTint * (1.0 - cloudShadow * 0.65) + vec3(0.66, 0.88, 1.0) * spec * 0.68;

      // 流動雲層本體：受向陽白光、晨昏柔和暖橘散射、以及暗面大氣反照著色
      vec3 cloudLitCol = mix(vec3(0.24, 0.44, 0.72), vec3(0.88, 0.96, 1.0), diff) * cloudSelfLit;
      cloudLitCol += vec3(1.0, 0.60, 0.30) * twilight * 0.38 * cloudSelfLit;
      dayColor = mix(dayColor, cloudLitCol * (0.15 + 0.96 * diff + twilight * 0.24), cloudMask);

      // 夜間暗面神經城市燈火網（透過雲層縫隙自然透出）
      float nightMask = smoothstep(0.14, -0.28, ndotl);
      float cityMesh = fbm(objN * 14.0);
      float cityGlow = smoothstep(0.60, 0.76, cityMesh) * landMask * nightMask * (1.0 - cloudMask * 0.72);
      float pulse = 0.82 + 0.18 * sin(uTime * 2.2 + objN.x * 12.0 + objN.z * 10.0);
      vec3 nightLights = mix(vec3(0.28, 0.84, 0.96), vec3(1.0, 0.78, 0.38), smoothstep(0.66, 0.78, cityMesh)) * cityGlow * 1.18 * pulse;

      // 暗面高緯度極光帶（在磁極上空柔和波動）
      float polarBand = smoothstep(0.56, 0.78, abs(objN.y)) * (1.0 - smoothstep(0.84, 0.97, abs(objN.y)));
      float aurWave = fbm(vec3(objN.x * 5.2 + uTime * 0.18, objN.y * 3.0, objN.z * 5.2 - uTime * 0.14));
      float aurCurtain = smoothstep(0.46, 0.78, aurWave) * polarBand * smoothstep(0.25, -0.25, ndotl);
      vec3 auroraCol = mix(vec3(0.12, 0.95, 0.68), vec3(0.64, 0.32, 1.0), smoothstep(0.55, 0.82, aurWave)) * aurCurtain * 0.52;

      // 極細球面神經經緯微紋（微弱收斂以襯托放大後成為視覺主體的多語／搜尋文字）
      float latGrid = smoothstep(0.978, 0.996, abs(sin(objN.y * 18.85)));
      float lonGrid = smoothstep(0.984, 0.997, abs(sin(atan(objN.z, objN.x) * 6.0)));
      vec3 gridGlow = vec3(0.24, 0.74, 0.96) * max(latGrid, lonGrid) * 0.075 * (1.0 - cloudMask * 0.55);

      // 物理瑞利大氣透視散射（切線光學深度隨視角指數增厚 + 晨昏紅移）
      float airPath = pow(1.0 - ndotv, 2.35);
      vec3 rayleighDay = mix(vec3(0.16, 0.48, 0.96), vec3(0.46, 0.92, 1.0), smoothstep(-0.25, 0.75, ndotl));
      vec3 rayleighRim = mix(rayleighDay, vec3(1.0, 0.54, 0.24), twilight * 0.62);
      vec3 finalCol = dayColor + nightLights + auroraCol + gridGlow + rayleighRim * airPath * (0.42 + 0.66 * diff + twilight * 0.35);

      gl_FragColor = vec4(finalCol, 1.0);
    }
  `;

  const GL_ATMO_VS = `
    attribute vec3 aPos;
    uniform mat4 uProj;
    uniform mat4 uModelView;
    varying vec3 vViewPos;
    varying vec3 vCenterView;
    varying vec3 vLightObj;
    void main() {
      vec3 p = aPos * 1.19;
      vec4 vp = uModelView * vec4(p, 1.0);
      vViewPos = vp.xyz;
      vCenterView = (uModelView * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
      vec3 lightView = normalize(vec3(-0.68, 0.48, 0.56));
      vLightObj = normalize((vec4(lightView, 0.0) * uModelView).xyz);
      gl_Position = uProj * vp;
    }
  `;

  const GL_ATMO_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform float uTime;
    uniform vec3 uTint;
    uniform mat4 uModelView;
    varying vec3 vViewPos;
    varying vec3 vCenterView;
    varying vec3 vLightObj;

    float hash3(vec3 p) {
      p = fract(p * 0.3183099 + vec3(0.13, 0.19, 0.29));
      p *= 17.0;
      return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
    }

    float noise3(vec3 p) {
      vec3 i = floor(p);
      vec3 f = fract(p);
      f = f * f * (3.0 - 2.0 * f);
      float n000 = hash3(i + vec3(0.0,0.0,0.0));
      float n100 = hash3(i + vec3(1.0,0.0,0.0));
      float n010 = hash3(i + vec3(0.0,1.0,0.0));
      float n110 = hash3(i + vec3(1.0,1.0,0.0));
      float n001 = hash3(i + vec3(0.0,0.0,1.0));
      float n101 = hash3(i + vec3(1.0,0.0,1.0));
      float n011 = hash3(i + vec3(0.0,1.0,1.0));
      float n111 = hash3(i + vec3(1.0,1.0,1.0));
      float nx00 = mix(n000, n100, f.x);
      float nx10 = mix(n010, n110, f.x);
      float nx01 = mix(n001, n101, f.x);
      float nx11 = mix(n011, n111, f.x);
      float nxy0 = mix(nx00, nx10, f.y);
      float nxy1 = mix(nx01, nx11, f.y);
      return mix(nxy0, nxy1, f.z);
    }

    float fbmAtmo(vec3 p) {
      float v = 0.0;
      float a = 0.52;
      for (int i = 0; i < 3; i++) {
        v += a * noise3(p);
        p = p * 2.07 + vec3(2.3, 5.1, 1.7);
        a *= 0.5;
      }
      return v;
    }

    void main() {
      // 真實物理光線-球殼光學深度積分（Rayleigh 空氣散射 + Henyey-Greenstein Mie 前向氣溶膠 + 流動平流層氣流 + 磁極極光幕）
      const float R_PLANET = 1.00;
      const float R_ATMO = 1.19;
      vec3 rd = normalize(vViewPos);
      vec3 C = vCenterView;
      vec3 oc = -C;
      float b = dot(oc, rd);
      float d2 = dot(oc, oc) - b * b;
      if (d2 >= R_ATMO * R_ATMO) discard;

      float tClosest = -b;
      float hAtmo = sqrt(max(0.0, R_ATMO * R_ATMO - d2));
      float tEnter = max(0.0, tClosest - hAtmo);
      float tExit = tClosest + hAtmo;

      bool hitPlanet = d2 < R_PLANET * R_PLANET;
      float tEnd = hitPlanet ? (tClosest - sqrt(max(0.0, R_PLANET * R_PLANET - d2))) : tExit;
      float pathLen = max(0.0, tEnd - tEnter);
      if (pathLen <= 0.0001) discard;

      vec3 L = normalize(vec3(-0.68, 0.48, 0.56));
      vec3 lightObj = normalize(vLightObj);

      // 物理散射相函數：Rayleigh 對稱散射 & Mie 前向輝光（Henyey-Greenstein g = 0.58）
      float cosTheta = dot(rd, L);
      float phaseR = 0.75 * (1.0 + cosTheta * cosTheta);
      float g = 0.58;
      float phaseM = (1.0 - g * g) / pow(max(0.15, 1.0 + g * g - 2.0 * g * cosTheta), 1.5);

      vec3 rayleighTint = mix(vec3(0.24, 0.64, 1.0), uTint, 0.36);
      vec3 mieTint = mix(vec3(0.76, 0.92, 1.0), vec3(1.0, 0.86, 0.66), 0.32);

      vec3 accumCol = vec3(0.0);
      float accumAlpha = 0.0;
      float stepLen = pathLen * 0.25;

      // 4 步體積光線步進穿過球殼大氣層
      for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float tSample = tEnter + (fi + 0.5) * stepLen;
        vec3 pView = rd * tSample;
        vec3 pRelView = pView - C;
        float rDist = length(pRelView);
        float alt = max(0.0, rDist - R_PLANET);

        // 氣壓標高指數衰減（低層 Mie 霧氣更貼地表、高層 Rayleigh 藍暈延展更遠）
        float densR = exp(-alt / 0.056);
        float densM = exp(-alt / 0.028);

        // 轉回行星物件座標，計算科氏力高空流動氣流與極光幕
        vec3 pObj = (vec4(pRelView, 0.0) * uModelView).xyz;
        vec3 dirObj = normalize(pObj);
        float cosSun = dot(dirObj, lightObj);

        // 太陽穿過曲面大氣層的物理透射（向陽青白 -> 晨昏夕陽金橘紅移 -> 背陽深藍微光）
        float sunLit = smoothstep(-0.34, 0.48, cosSun);
        float twA = (cosSun - 0.02) / 0.22;
        float twilight = exp(-twA * twA);

        // 流動平流層氣流與卷雲流紋（隨緯度分速繞轉並具鮮明流體絲帶感）
        float flowAng = uTime * (0.18 + sin(dirObj.y * 5.0) * 0.085);
        float fc = cos(flowAng), fs = sin(flowAng);
        vec3 fp = vec3(fc * dirObj.x - fs * dirObj.z, dirObj.y, fs * dirObj.x + fc * dirObj.z);
        float stream1 = fbmAtmo(fp * 3.6 + vec3(uTime * 0.10, -uTime * 0.06, 0.0));
        float stream2 = fbmAtmo(fp * 6.4 + vec3(stream1 * 1.65, uTime * 0.14, -stream1 * 1.35));
        float wispFlow = 0.58 + 0.88 * smoothstep(0.28, 0.76, stream2);

        // 瑞利 + 米氏層疊散射（向陽青藍大氣光環＋晨昏線柔和暖金夕陽紅移）
        vec3 scatterR = mix(rayleighTint, vec3(1.0, 0.56, 0.26), twilight * 0.46) * densR * phaseR * (0.18 + 0.96 * sunLit);
        vec3 scatterM = mix(mieTint, vec3(1.0, 0.66, 0.36), twilight * 0.38) * densM * (0.30 + 0.26 * phaseM) * (0.14 + 0.98 * sunLit) * wispFlow;

        // 磁極高空電離層極光簾幕（於兩極高緯度、海拔 0.03~0.11 間搖曳起舞）
        float polar = smoothstep(0.56, 0.76, abs(dirObj.y)) * (1.0 - smoothstep(0.86, 0.98, abs(dirObj.y)));
        float altArg = (alt - 0.055) / 0.038;
        float altAur = exp(-altArg * altArg);
        float curtain = smoothstep(0.38, 0.76, fbmAtmo(vec3(dirObj.x * 6.4 + uTime * 0.32, alt * 12.0 - uTime * 0.42, dirObj.z * 6.4 - uTime * 0.24)));
        float aurVis = polar * altAur * curtain * (0.42 + 0.68 * smoothstep(0.40, -0.30, cosSun));
        vec3 aurora = mix(vec3(0.14, 0.98, 0.76), vec3(0.70, 0.36, 1.0), clamp(alt * 9.5, 0.0, 1.0)) * aurVis * 1.58;

        // 高空神經電離氣輝脈動波紋
        float ionWave = 0.84 + 0.16 * sin(dirObj.y * 16.0 - uTime * 2.5 + stream1 * 6.5);

        accumCol += (scatterR * 0.86 + scatterM * 0.62 + aurora) * ionWave * stepLen;
        accumAlpha += (densR * 0.68 + densM * 0.48 + aurVis * 0.62) * stepLen;
      }

      // 外球殼邊界平滑衰減至 0（杜絕硬邊接縫）
      float dClosest = sqrt(max(0.0, d2));
      float outerEdge = smoothstep(R_ATMO, R_ATMO - 0.068, dClosest);
      // 行星正面碟盤上稍微收斂，避免過度遮蓋地表城市光網，同時保留真實地平線亮環與流動高空霧氣
      float diskSoft = hitPlanet ? (0.46 + 0.54 * pow(clamp(dClosest / R_PLANET, 0.0, 1.0), 2.2)) : 1.0;

      vec3 finalAtmo = accumCol * outerEdge * diskSoft * 1.52;
      float finalAlpha = clamp(accumAlpha * outerEdge * diskSoft * 0.95, 0.0, 0.96);
      gl_FragColor = vec4(finalAtmo, finalAlpha);
    }
  `;

  const GL_SYNAPSE_VS = `
    attribute vec3 aPos;
    attribute float aPhase;
    attribute float aSeed;
    uniform mat4 uProj;
    uniform mat4 uModelView;
    varying float vPhase;
    varying float vSeed;
    varying float vDepth;
    void main() {
      vPhase = aPhase;
      vSeed = aSeed;
      vec4 vp = uModelView * vec4(aPos, 1.0);
      vDepth = vp.z;
      gl_Position = uProj * vp;
    }
  `;

  const GL_SYNAPSE_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform float uTime;
    varying float vPhase;
    varying float vSeed;
    varying float vDepth;
    void main() {
      float wave = fract(vPhase - uTime * (0.42 + vSeed * 0.35) + vSeed * 7.3);
      float pulse = smoothstep(0.84, 1.0, wave);
      vec3 baseCol = vec3(0.28, 0.76, 0.98);
      vec3 pulseCol = mix(vec3(0.65, 0.96, 1.0), vec3(0.86, 0.64, 1.0), fract(vSeed * 3.7));
      vec3 col = mix(baseCol, pulseCol, pulse);
      float alpha = 0.14 + pulse * 0.68;
      gl_FragColor = vec4(col, alpha);
    }
  `;

  const GL_PARTICLE_VS = `
    attribute vec3 aPos;
    attribute vec3 aColor;
    attribute float aSize;
    uniform mat4 uProj;
    uniform mat4 uModelView;
    uniform float uDpr;
    varying vec3 vColor;
    void main() {
      vColor = aColor;
      vec4 vp = uModelView * vec4(aPos, 1.0);
      gl_Position = uProj * vp;
      float dist = max(0.8, -vp.z);
      gl_PointSize = clamp((aSize * uDpr * 4.5) / dist, 1.2, 58.0);
    }
  `;

  const GL_PARTICLE_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    varying vec3 vColor;
    void main() {
      vec2 c = gl_PointCoord - vec2(0.5);
      float r = length(c);
      if (r > 0.5) discard;
      float glow = pow(1.0 - r * 2.0, 1.85);
      gl_FragColor = vec4(vColor, glow);
    }
  `;

  function compileShader(gl, type, src) {
    const sh = gl.createShader(type);
    gl.shaderSource(sh, src);
    gl.compileShader(sh);
    if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) {
      console.warn('WebGL shader error:', gl.getShaderInfoLog(sh));
      gl.deleteShader(sh);
      return null;
    }
    return sh;
  }

  function createProgram(gl, vsSrc, fsSrc) {
    const vs = compileShader(gl, gl.VERTEX_SHADER, vsSrc);
    const fs = compileShader(gl, gl.FRAGMENT_SHADER, fsSrc);
    if (!vs || !fs) return null;
    const p = gl.createProgram();
    gl.attachShader(p, vs);
    gl.attachShader(p, fs);
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) {
      console.warn('WebGL link error:', gl.getProgramInfoLog(p));
      return null;
    }
    return p;
  }

  /* =====================================================================
     1.5. 主頁 360° 全景動態星海穹頂（隨中央神經網絡球 3D 轉動同步切換四大宇宙星域）
        - Sector 1 (0°):   青藍銀河核心與星際塵埃暗帶
        - Sector 2 (90°):  極光紫羅蘭與玫紅電離星雲海
        - Sector 3 (180°): 遙遠側視 3D 旋渦星系與電光藍雙星簇
        - Sector 4 (270°): 黃金超巨星日冕、光束與琥珀星塵雲
     ===================================================================== */
  const GL_SKY_VS = `
    attribute vec2 aPos;
    varying vec2 vUv;
    void main() {
      vUv = aPos;
      gl_Position = vec4(aPos, 0.0, 1.0);
    }
  `;

  const GL_SKY_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif

    varying vec2 vUv;
    uniform vec2 uRes;
    uniform float uTime;
    uniform float uRotY;
    uniform float uRotX;
    uniform float uSpin;

    vec3 rotX3(vec3 v, float a) {
      float c = cos(a), s = sin(a);
      return vec3(v.x, c * v.y - s * v.z, s * v.y + c * v.z);
    }
    vec3 rotY3(vec3 v, float a) {
      float c = cos(a), s = sin(a);
      return vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z);
    }

    float hash3(vec3 p) {
      p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));
      p *= 17.0;
      return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
    }

    float noise3(vec3 x) {
      vec3 i = floor(x);
      vec3 f = fract(x);
      f = f * f * (3.0 - 2.0 * f);
      float n000 = hash3(i + vec3(0.0, 0.0, 0.0));
      float n100 = hash3(i + vec3(1.0, 0.0, 0.0));
      float n010 = hash3(i + vec3(0.0, 1.0, 0.0));
      float n110 = hash3(i + vec3(1.0, 1.0, 0.0));
      float n001 = hash3(i + vec3(0.0, 0.0, 1.0));
      float n101 = hash3(i + vec3(1.0, 0.0, 1.0));
      float n011 = hash3(i + vec3(0.0, 1.0, 1.0));
      float n111 = hash3(i + vec3(1.0, 1.0, 1.0));
      float nx00 = mix(n000, n100, f.x);
      float nx10 = mix(n010, n110, f.x);
      float nx01 = mix(n001, n101, f.x);
      float nx11 = mix(n011, n111, f.x);
      float nxy0 = mix(nx00, nx10, f.y);
      float nxy1 = mix(nx01, nx11, f.y);
      return mix(nxy0, nxy1, f.z);
    }

    float fbm3(vec3 p) {
      float v = 0.0;
      float a = 0.52;
      for (int i = 0; i < 3; i++) {
        v += a * noise3(p);
        p = p * 2.08 + vec3(1.9, 7.3, 3.1);
        a *= 0.5;
      }
      return v;
    }

    void main() {
      vec2 p = vUv;
      p.x *= uRes.x / max(1.0, uRes.y);
      vec3 rd = normalize(vec3(p * 0.72, -1.0));
      vec3 d = normalize(rotY3(rotX3(rd, -uRotX), -uRotY));

      // 四大方位的星海色譜權重（隨球體 360° 旋轉與四大子分頁面向做鮮明差分）
      float wAzure  = pow(max(0.0, dot(d, normalize(vec3(0.0, 0.22, -0.97)))), 1.35);
      float wViolet = pow(max(0.0, dot(d, normalize(vec3(0.97, 0.22, 0.0)))), 1.35);
      float wCobalt = pow(max(0.0, dot(d, normalize(vec3(0.0, 0.22, 0.97)))), 1.35);
      float wAmber  = pow(max(0.0, dot(d, normalize(vec3(-0.97, 0.22, 0.0)))), 1.35);

      // 統一深邃天文墨黑星海基底：第一眼呈現渾然一體的靜謐深空，細看才顯露四大星域的幽微色溫差
      float elev = clamp(d.y * 0.5 + 0.5, 0.0, 1.0);
      vec3 col = mix(vec3(0.004, 0.006, 0.014), vec3(0.008, 0.013, 0.028), elev);
      col += wAzure  * vec3(0.004, 0.017, 0.032);
      col += wViolet * vec3(0.020, 0.006, 0.034);
      col += wCobalt * vec3(0.004, 0.012, 0.034);
      col += wAmber  * vec3(0.024, 0.011, 0.005);

      // 3D 程序化幽暗星際雲氣與暗塵裂谷（寫實天文暗空攝影曝光，避免霓虹過亮干擾文字與星辰）
      float n1 = fbm3(d * 2.8 + vec3(uTime * 0.007, 0.0, -uTime * 0.005));
      float n2 = fbm3(d * 5.6 + vec3(n1 * 1.45, -n1 * 0.95, uTime * 0.004));
      float dust = smoothstep(0.42, 0.72, fbm3(d * 4.5 + vec3(3.1, 1.7, 5.3)));

      // 貫穿 360° 穹頂的寫實暗空傾斜銀河帶
      vec3 gNormal = normalize(vec3(0.32, 0.86, 0.39));
      float gLat = dot(d, gNormal);
      float milkyBand = exp(-gLat * gLat * 12.5);
      float milkyCore = milkyBand * smoothstep(0.28, 0.80, n2) * (1.0 - dust * 0.64);

      // 1. /search 幽青暗藍銀河星域（Sector 1: -Z）
      vec3 azureNeb = mix(vec3(0.02, 0.11, 0.24), vec3(0.09, 0.36, 0.48), smoothstep(0.32, 0.80, n2));
      col += azureNeb * (milkyCore * (0.28 + wAzure * 0.32) + wAzure * smoothstep(0.30, 0.78, n1) * 0.24);
      col += vec3(0.46, 0.66, 0.82) * milkyBand * pow(max(0.0, n2), 3.0) * (0.14 + wAzure * 0.16) * (1.0 - dust * 0.66);

      // 2. /images 幽紫微光星雲海（Sector 2: +X）
      float ridge = 1.0 - abs(n2 * 2.0 - 1.0);
      vec3 violetNeb = mix(vec3(0.14, 0.04, 0.28), vec3(0.38, 0.13, 0.38), smoothstep(0.34, 0.82, n2));
      violetNeb += vec3(0.10, 0.36, 0.46) * pow(ridge, 3.0) * 0.32;
      col += violetNeb * wViolet * (0.16 + smoothstep(0.26, 0.78, n1) * 0.34) * (1.0 - dust * 0.44);

      // 3. /sites 深淵鈷藍星雲帷幕（Sector 3: +Z）
      vec3 cobaltNeb = mix(vec3(0.02, 0.07, 0.22), vec3(0.10, 0.26, 0.48), smoothstep(0.28, 0.78, n2));
      cobaltNeb += vec3(0.24, 0.42, 0.64) * pow(ridge, 3.6) * 0.20;
      col += cobaltNeb * wCobalt * (0.14 + smoothstep(0.28, 0.78, n1) * 0.28) * (1.0 - dust * 0.44);

      // 4. /pages 暗琥珀星塵帶（Sector 4: -X）
      vec3 amberNeb = mix(vec3(0.22, 0.08, 0.04), vec3(0.42, 0.26, 0.10), smoothstep(0.30, 0.78, n2));
      amberNeb += vec3(0.36, 0.14, 0.22) * smoothstep(0.50, 0.85, n1) * 0.22;
      col += amberNeb * wAmber * (0.15 + smoothstep(0.26, 0.78, n1) * 0.32) * (1.0 - dust * 0.42);

      // 地標 A（/sites 右上空）：廣義相對論史瓦西測地線光線追蹤寫實黑洞（Interstellar Gargantua 級物理吸積盤、愛因斯坦光子環、都卜勒紅藍移與重力透鏡彎折背景星光）
      vec3 bhDir = normalize(vec3(-0.46, 0.08, 0.88));
      float bhDot = dot(d, bhDir);
      if (bhDot > 0.70) {
        vec3 bhU = normalize(cross(vec3(0.0, 1.0, 0.0), bhDir));
        vec3 bhV = cross(bhDir, bhU);
        vec2 bxy = vec2(dot(d, bhU), dot(d, bhV)) / max(0.2, bhDot);
        float bc = 0.961, bs = 0.276;
        vec2 q = vec2(bc * bxy.x - bs * bxy.y, bs * bxy.x + bc * bxy.y);
        float bhFade = smoothstep(0.70, 0.80, bhDot);

        // 黑洞局部 3D 相機與史瓦西時空（r_s = 1.0, 光子球 r = 1.5, 臨界撞擊參數 b_crit = 2.598）
        const float CAM_D = 18.0;
        const float TILT_SIN = 0.208;
        const float TILT_COS = 0.978;
        vec3 ro = vec3(0.0, CAM_D * TILT_SIN, CAM_D * TILT_COS);
        vec3 fwd = vec3(0.0, -TILT_SIN, -TILT_COS);
        vec3 rgt = vec3(1.0, 0.0, 0.0);
        vec3 upv = vec3(0.0, TILT_COS, -TILT_SIN);
        vec3 rdBH = normalize(fwd + (q.x * rgt + q.y * upv) * 1.58);

        vec3 pos = ro;
        vec3 vel = rdBH;
        vec3 Lvec = cross(pos, vel);
        float h2 = dot(Lvec, Lvec);

        vec3 diskAccum = vec3(0.0);
        float trans = 1.0;
        bool captured = false;
        float minR = 100.0;

        // 精確史瓦西零測地線積分：d²r/dλ² = -(3/2) * r_s * h² * r / |r|^5
        for (int i = 0; i < 52; i++) {
          float r2 = dot(pos, pos);
          float r = sqrt(r2);
          minR = min(minR, r);
          if (r < 1.03) {
            captured = true;
            break;
          }
          if (r > 23.0 && dot(pos, vel) > 0.0) {
            break;
          }
          float vMag = max(1.0, length(vel));
          float stepDt = clamp(r * 0.105, 0.055, 1.40) / vMag;
          vec3 acc = -1.5 * h2 * pos / max(0.0001, r2 * r2 * r);
          vec3 prevPos = pos;
          vel += acc * stepDt;
          pos += vel * stepDt;

          // 光線穿越赤道面（y = 0）時採樣克卜勒差速湍流電漿吸積盤（可自然多次穿越產生上下重力透鏡拱弧與光子環！）
          if (prevPos.y * pos.y <= 0.0) {
            float denom = abs(prevPos.y - pos.y);
            float frac = denom > 0.00001 ? clamp(abs(prevPos.y) / denom, 0.0, 1.0) : 0.5;
            vec3 hit = mix(prevPos, pos, frac);
            float dr = length(hit.xz);

            if (dr > 1.75 && dr < 10.6) {
              // 內最穩圓軌道（ISCO）陡峭收斂至事件視界，外側柔和消散於星際塵埃
              float innerProf = smoothstep(1.82, 2.75, dr);
              float outerProf = pow(clamp(1.0 - (dr - 2.3) / 8.3, 0.0, 1.0), 1.65);
              float radialProf = innerProf * outerProf;

              // 克卜勒差速旋轉角速度 ω ∝ r^-1.35（內圈電漿高速撕裂旋轉、外圈緩慢纏繞）
              float phi = (abs(hit.x) + abs(hit.z) > 0.0001) ? atan(hit.z, hit.x) : 0.0;
              float omega = 1.65 / pow(dr, 1.35);
              float swirl = phi + uTime * omega + 4.4 / sqrt(dr);

              // 多尺度磁流體湍流絲帶 + 細密熾熱軌道環紋 + 暗塵吸收溝槽
              float f1 = fbm3(vec3(cos(swirl) * 2.1, sin(swirl) * 2.1, dr * 0.68));
              float f2 = fbm3(vec3(cos(swirl * 2.0 + f1 * 2.4) * 3.6, sin(swirl * 2.0 + f1 * 2.4) * 3.6, dr * 1.45 - uTime * 0.08));
              float rings = 0.52 + 0.48 * sin(dr * 8.2 + f1 * 4.2);
              float dustLane = smoothstep(0.24, 0.72, f1 * 0.55 + f2 * 0.45);
              float filament = clamp((0.28 + 0.72 * dustLane) * (0.58 + 0.68 * rings), 0.06, 1.55);

              // 真實 3D 相對論都卜勒聚束增亮（左側朝向觀測者白藍熾熱、右側遠離觀測者暗紅琥珀）+ 重力紅移
              vec3 tangVel = normalize(vec3(-hit.z, 0.0, hit.x));
              vec3 toCam = -normalize(vel);
              float beta = clamp(0.52 / sqrt(max(1.25, dr * 0.52)), 0.08, 0.54);
              float gDoppler = sqrt(max(0.10, 1.0 - beta * beta)) / max(0.24, 1.0 - beta * dot(tangVel, toCam));
              float gGrav = sqrt(max(0.08, 1.0 - 1.0 / max(1.04, dr)));
              float gTot = gDoppler * gGrav;
              float beaming = pow(clamp(gTot, 0.28, 2.15), 2.35);

              // 物理黑體輻射色溫曲線（深緋琥珀 -> 熾熱金橘 -> 白金 -> 藍白高溫核心）
              float temp = clamp((2.95 / pow(dr, 0.64)) * pow(max(0.05, gTot), 0.85) * (0.56 + 0.60 * filament), 0.05, 1.75);
              vec3 bbCol = mix(vec3(0.46, 0.08, 0.02), vec3(0.98, 0.42, 0.10), smoothstep(0.08, 0.48, temp));
              bbCol = mix(bbCol, vec3(1.00, 0.85, 0.58), smoothstep(0.46, 0.96, temp));
              bbCol = mix(bbCol, vec3(0.88, 0.95, 1.00), smoothstep(0.96, 1.58, temp));

              float emit = radialProf * filament * beaming * 1.15;
              diskAccum += trans * bbCol * emit;
              trans *= exp(-radialProf * (0.34 + 0.62 * filament));
              if (trans < 0.02) break;
            }
          }
        }

        // 極銳利愛因斯坦光子球亮環（緊貼臨界軌道 r ≈ 1.5 的高階繞射光線）
        float prArg = (minR - 1.52) / 0.11;
        float pgArg = (minR - 1.68) / 0.42;
        float photonRing = (!captured) ? exp(-prArg * prArg) * 0.92 : 0.0;
        float photonGlow = (!captured) ? exp(-pgArg * pgArg) * 0.22 : 0.0;
        vec3 ringCol = mix(vec3(1.0, 0.78, 0.46), vec3(0.92, 0.97, 1.0), clamp(photonRing, 0.0, 1.0));
        diskAccum += trans * ringCol * (photonRing + photonGlow);

        // 事件視界絕對吞噬背景光；逃逸光線則依真實偏折角扭曲周圍星雲與形成彎曲愛因斯坦星弧
        vec3 bhBg = vec3(0.0);
        if (!captured) {
          vec3 vEsc = normalize(vel);
          vec2 defLoc = vec2(dot(vEsc - rdBH, rgt), dot(vEsc - rdBH, upv));
          vec2 defBxy = vec2(bc * defLoc.x + bs * defLoc.y, -bs * defLoc.x + bc * defLoc.y);
          vec3 dLensed = normalize(d + (defBxy.x * bhU + defBxy.y * bhV) * 0.52);

          // 重力透鏡扭曲後的背景星點（自然拉成貼合黑洞輪廓的微光愛因斯坦弧）
          vec3 sCell = floor(dLensed * 135.0);
          vec3 sFrac = fract(dLensed * 135.0) - 0.5;
          float sRand = hash3(sCell);
          float lensedStar = smoothstep(0.986, 0.999, sRand) * exp(-dot(sFrac, sFrac) * 46.0);
          float arcBoost = 1.0 + exp(-max(0.0, minR - 1.5) * 1.4) * 1.8;
          vec3 starTint = mix(vec3(0.76, 0.88, 1.0), vec3(1.0, 0.90, 0.74), fract(sRand * 37.3));

          bhBg = col + starTint * lensedStar * arcBoost * 1.35;
        }

        // 攝影機微弱光學暈光（襯托吸積盤真實高動態亮度，不破壞事件視界純黑核心）
        float softBloom = exp(-length(q) * 5.8) * (captured ? 0.05 : 0.16);
        vec3 bhFinal = bhBg * trans + diskAccum + vec3(0.96, 0.56, 0.24) * softBloom;
        col = mix(col, bhFinal, bhFade);
      }

      // 地標 A2（/sites 左上空）：自然不規則冰藍絲狀面紗星雲（Veil Nebula Filaments）
      vec3 veilDir = normalize(vec3(0.44, 0.36, 0.82));
      float veilDot = dot(d, veilDir);
      if (veilDot > 0.72) {
        float vf = smoothstep(0.72, 0.90, veilDot);
        float fil1 = 1.0 - abs(fbm3(d * 8.2 + vec3(1.2, -0.8, uTime * 0.008)) * 2.0 - 1.0);
        float fil2 = 1.0 - abs(fbm3(d * 13.5 + vec3(fil1 * 1.1, 2.4, -0.5)) * 2.0 - 1.0);
        vec3 veilCol = vec3(0.12, 0.38, 0.68) * pow(fil1, 3.6) * 0.36
                     + vec3(0.42, 0.62, 0.85) * pow(fil2, 4.4) * 0.28;
        col += veilCol * vf * (1.0 - dust * 0.45);
      }

      // 地標 B（/pages 右上空）：黃金超巨星自然日冕散射與電影變形光斑（適度收斂以融入暗空）
      vec3 sunDir = normalize(vec3(-0.85, 0.44, -0.28));
      float sunDot = dot(d, sunDir);
      if (sunDot > 0.48) {
        vec3 sunU = normalize(cross(vec3(0.0, 1.0, 0.0), sunDir));
        vec3 sunV = cross(sunDir, sunU);
        vec2 sxy = vec2(dot(d, sunU), dot(d, sunV)) / max(0.2, sunDot);
        float sr = length(sxy);
        float coronaNoise = 0.65 + 0.35 * fbm3(d * 10.0 + vec3(uTime * 0.03, -uTime * 0.02, 0.0));
        float core = exp(-sr * 34.0) * 1.55;
        float corona = exp(-sr * 6.4) * coronaNoise;
        float anamorphic = exp(-abs(sxy.y) * 56.0) * exp(-abs(sxy.x) * 3.8) * 0.56;
        float vertGlint = exp(-abs(sxy.x) * 72.0) * exp(-abs(sxy.y) * 8.0) * 0.24;
        vec3 sunCol = vec3(1.0, 0.96, 0.86) * core
                    + vec3(0.92, 0.56, 0.18) * corona * 0.52
                    + vec3(0.98, 0.78, 0.48) * (anamorphic + vertGlint);
        col += sunCol * smoothstep(0.48, 0.72, sunDot);
      }

      // 地標 C（/images 左右上空）：極光紫星雲雙核心星團脈衝（柔和微光）
      vec3 nebKnot1 = normalize(vec3(0.84, 0.42, -0.34));
      float kDot1 = dot(d, nebKnot1);
      if (kDot1 > 0.74) {
        float kr = acos(clamp(kDot1, -1.0, 1.0));
        float pulse = 0.88 + 0.12 * sin(uTime * 1.6);
        col += (vec3(0.22, 0.64, 0.78) * exp(-kr * 16.0) * 0.46 + vec3(0.62, 0.24, 0.68) * exp(-kr * 7.4) * 0.32) * pulse;
      }
      vec3 nebKnot2 = normalize(vec3(0.86, 0.36, 0.34));
      float kDot2 = dot(d, nebKnot2);
      if (kDot2 > 0.78) {
        float kr2 = acos(clamp(kDot2, -1.0, 1.0));
        col += (vec3(0.66, 0.28, 0.58) * exp(-kr2 * 14.0) * 0.38 + vec3(0.38, 0.22, 0.68) * exp(-kr2 * 7.2) * 0.26);
      }

      // 轉動加速時的微妙能量流光
      col *= (1.0 + uSpin * 0.22);

      // 電影感柔和高光壓縮（防止星系核心與日冕過曝死白）
      col = col / (1.0 + col * 0.42);
      gl_FragColor = vec4(col, 1.0);
    }
  `;

  const GL_SKY_STAR_VS = `
    attribute vec3 aPos;
    attribute vec3 aColor;
    attribute vec3 aMeta;
    uniform mat4 uProj;
    uniform mat4 uRot;
    uniform float uTime;
    uniform float uDpr;
    uniform float uSpin;
    varying vec3 vColor;
    varying float vTwinkle;
    varying float vSpike;
    void main() {
      vec4 vp = uRot * vec4(aPos, 1.0);
      gl_Position = uProj * vp;
      vColor = aColor;
      vTwinkle = 0.64 + 0.36 * sin(uTime * 1.7 + aMeta.y) + uSpin * 0.26;
      vSpike = aMeta.z;
      gl_PointSize = clamp(aMeta.x * uDpr * (1.0 + uSpin * 0.22), 1.3, 30.0);
    }
  `;

  const GL_SKY_STAR_FS = `
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    varying vec3 vColor;
    varying float vTwinkle;
    varying float vSpike;
    void main() {
      vec2 c = gl_PointCoord - vec2(0.5);
      float r = length(c);
      if (r > 0.5) discard;
      float alpha = 0.0;
      if (vSpike > 0.5) {
        float core = exp(-r * 13.0) * 1.25 + exp(-r * 5.2) * 0.34;
        float spX = exp(-abs(c.y) * 28.0) * exp(-abs(c.x) * 4.8);
        float spY = exp(-abs(c.x) * 28.0) * exp(-abs(c.y) * 4.8);
        alpha = (core + (spX + spY) * 0.68) * vTwinkle;
      } else {
        alpha = pow(max(0.0, 1.0 - r * 2.0), 2.15) * vTwinkle;
      }
      gl_FragColor = vec4(vColor, clamp(alpha, 0.0, 1.0));
    }
  `;

  const GL_SKY_LINE_VS = `
    attribute vec3 aPos;
    attribute vec4 aColor;
    uniform mat4 uProj;
    uniform mat4 uRot;
    varying vec4 vColor;
    void main() {
      vec4 vp = uRot * vec4(aPos, 1.0);
      gl_Position = uProj * vp;
      vColor = aColor;
    }
  `;

  const GL_SKY_LINE_FS = `
    precision mediump float;
    uniform float uAlphaScale;
    varying vec4 vColor;
    void main() {
      gl_FragColor = vec4(vColor.rgb, vColor.a * uAlphaScale);
    }
  `;

  // 8 座真實星空經典星座（精確相對星位、真實恆星光譜色與星等，均勻環布 360° 天球可見仰角）
  const REAL_CONSTELLATIONS = [
    { // 獵戶座 Orion（0° 左上空：參宿四紅超巨星、參宿七藍超巨星、標誌性獵戶腰帶三星）
      az: -24, el: -3, scale: 1.05,
      stars: [
        [-5.2,  8.4, 1.00, [1.00, 0.68, 0.46]], // Betelgeuse 參宿四
        [ 4.6,  6.8, 0.72, [0.76, 0.89, 1.00]], // Bellatrix 參宿五
        [-1.8,  0.4, 0.76, [0.80, 0.92, 1.00]], // Alnitak 參宿一
        [ 0.1,  1.2, 0.80, [0.82, 0.94, 1.00]], // Alnilam 參宿二
        [ 2.0,  2.0, 0.72, [0.80, 0.92, 1.00]], // Mintaka 參宿三
        [-4.2, -7.2, 0.68, [0.82, 0.92, 1.00]], // Saiph 參宿六
        [ 5.4, -7.8, 1.00, [0.72, 0.88, 1.00]]  // Rigel 參宿七
      ],
      edges: [[0,1],[0,2],[1,4],[2,3],[3,4],[2,5],[4,6],[5,6]]
    },
    { // 大熊座・北斗七星 Big Dipper（0° 右上空）
      az: 25, el: 7, scale: 1.10,
      stars: [
        [-9.2,  3.8, 0.86, [1.00, 0.88, 0.68]], // Dubhe 天樞
        [-8.6, -1.6, 0.74, [0.88, 0.94, 1.00]], // Merak 天璇
        [-2.8, -2.6, 0.72, [0.88, 0.94, 1.00]], // Phecda 天璣
        [-1.4,  2.2, 0.60, [0.90, 0.95, 1.00]], // Megrez 天權
        [ 3.4,  3.4, 0.88, [0.90, 0.96, 1.00]], // Alioth 玉衡
        [ 7.4,  4.4, 0.78, [0.86, 0.94, 1.00]], // Mizar 開陽
        [11.8,  1.4, 0.84, [0.76, 0.90, 1.00]]  // Alkaid 搖光
      ],
      edges: [[0,1],[1,2],[2,3],[3,0],[3,4],[4,5],[5,6]]
    },
    { // 仙后座 Cassiopeia（+65° 標誌 W 字星鏈）
      az: 66, el: 6, scale: 1.05,
      stars: [
        [-8.4,  2.4, 0.76, [1.00, 0.95, 0.84]], // Caph
        [-4.2, -2.6, 0.82, [1.00, 0.82, 0.58]], // Schedar
        [ 0.2,  1.2, 0.80, [0.76, 0.90, 1.00]], // Gamma Cas
        [ 4.6, -2.4, 0.70, [0.86, 0.94, 1.00]], // Ruchbah
        [ 8.6,  2.8, 0.64, [0.78, 0.90, 1.00]]  // Segin
      ],
      edges: [[0,1],[1,2],[2,3],[3,4]]
    },
    { // 天鵝座 Cygnus 北十字（+106° /images 星空）
      az: 106, el: -2, scale: 1.10,
      stars: [
        [ 0.0,  9.2, 0.96, [0.86, 0.94, 1.00]], // Deneb 天津四
        [ 0.2,  1.8, 0.80, [1.00, 0.95, 0.82]], // Sadr 天津一
        [-7.8,  3.8, 0.70, [1.00, 0.88, 0.68]], // Gienah
        [ 7.6, -0.4, 0.68, [0.86, 0.94, 1.00]], // Delta Cyg
        [ 0.6, -8.8, 0.72, [1.00, 0.84, 0.58]]  // Albireo 輦道增七
      ],
      edges: [[0,1],[1,4],[2,1],[1,3]]
    },
    { // 天琴座 Lyra（+138° 熾亮藍白織女星與平行四邊形）
      az: 138, el: 7, scale: 1.0,
      stars: [
        [-3.4,  4.8, 1.00, [0.78, 0.92, 1.00]], // Vega 織女一
        [-0.2,  2.4, 0.58, [0.90, 0.95, 1.00]], // Zeta
        [ 3.6,  1.4, 0.58, [0.90, 0.95, 1.00]], // Delta
        [ 2.6, -3.4, 0.68, [0.82, 0.92, 1.00]], // Gamma
        [-1.0, -2.4, 0.66, [0.84, 0.92, 1.00]]  // Beta
      ],
      edges: [[0,1],[1,2],[2,3],[3,4],[4,1]]
    },
    { // 南十字座 Crux（+162° /sites 左空與黑洞遙相呼應）
      az: 162, el: -3, scale: 1.0,
      stars: [
        [ 0.0,  5.6, 0.82, [1.00, 0.74, 0.52]], // Gacrux
        [ 0.2, -5.8, 0.96, [0.74, 0.88, 1.00]], // Acrux
        [-4.2,  0.8, 0.90, [0.76, 0.90, 1.00]], // Mimosa
        [ 3.8, -0.2, 0.68, [0.84, 0.92, 1.00]]  // Imai
      ],
      edges: [[0,1],[2,3]]
    },
    { // 天蠍座 Scorpius（-140° 心宿二紅超巨星與蠍尾弧鉤）
      az: -140, el: -5, scale: 1.08,
      stars: [
        [-7.6,  6.2, 0.70, [0.80, 0.90, 1.00]], // Graffias
        [-8.4,  3.2, 0.74, [0.80, 0.90, 1.00]], // Dschubba
        [-7.4,  0.4, 0.64, [0.84, 0.92, 1.00]], // Pi Sco
        [-4.2,  1.8, 1.00, [1.00, 0.62, 0.42]], // Antares 心宿二
        [-1.2, -1.6, 0.72, [1.00, 0.84, 0.62]], // Epsilon
        [ 1.6, -5.8, 0.66, [1.00, 0.86, 0.66]], // Zeta
        [ 5.4, -6.2, 0.74, [1.00, 0.92, 0.76]], // Sargas
        [ 7.6, -3.4, 0.88, [0.76, 0.90, 1.00]]  // Shaula 尾宿八
      ],
      edges: [[0,1],[1,2],[1,3],[3,4],[4,5],[5,6],[6,7]]
    },
    { // 獅子座 Leo（-76° /pages 軒轅十四與鐮刀獅頭）
      az: -76, el: -2, scale: 1.05,
      stars: [
        [-7.8, -3.6, 0.96, [0.78, 0.90, 1.00]], // Regulus 軒轅十四
        [-7.2,  0.6, 0.64, [0.90, 0.95, 1.00]], // Eta
        [-5.2,  3.6, 0.82, [1.00, 0.84, 0.56]], // Algieba 軒轅十二
        [-6.4,  6.4, 0.62, [0.94, 0.96, 1.00]], // Adhafera
        [-9.2,  7.4, 0.66, [1.00, 0.86, 0.64]], // Rasalas
        [ 3.6,  3.2, 0.74, [0.90, 0.95, 1.00]], // Zosma
        [ 2.8, -1.8, 0.66, [0.92, 0.95, 1.00]], // Chertan
        [ 9.6, -1.2, 0.86, [0.88, 0.94, 1.00]]  // Denebola 五帝座一
      ],
      edges: [[0,1],[1,2],[2,3],[3,4],[2,5],[5,7],[7,6],[6,0],[5,6]]
    }
  ];

  function celestialVec(azDeg, elDeg) {
    const az = (azDeg * Math.PI) / 180;
    const el = (elDeg * Math.PI) / 180;
    const ce = Math.cos(el);
    return [Math.sin(az) * ce, Math.sin(el), -Math.cos(az) * ce];
  }

  function createCosmicPanorama(canvas) {
    if (!canvas) return null;
    const gl = canvas.getContext('webgl', { alpha: false, antialias: false, powerPreference: 'high-performance' })
      || canvas.getContext('experimental-webgl', { alpha: false, antialias: false });
    if (!gl) return createStarfield(canvas, { count: 220 });
    canvas.addEventListener('webglcontextlost', (e) => { e.preventDefault(); });

    const skyProg = createProgram(gl, GL_SKY_VS, GL_SKY_FS);
    const starProg = createProgram(gl, GL_SKY_STAR_VS, GL_SKY_STAR_FS);
    const lineProg = createProgram(gl, GL_SKY_LINE_VS, GL_SKY_LINE_FS);
    if (!skyProg || !starProg) return createStarfield(canvas, { count: 220 });

    // Fullscreen quad VBO
    const quadBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, quadBuf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([
      -1, -1, 1, -1, -1, 1,
      -1, 1, 1, -1, 1, 1
    ]), gl.STATIC_DRAW);

    // 1. 建構 8 座真實星座主星與細緻星圖星座連線（固定於 3D 天球座標）
    const constStarPos = [], constStarCol = [], constStarMeta = [];
    const constLinePos = [], constLineCol = [];
    for (const c of REAL_CONSTELLATIONS) {
      const center = celestialVec(c.az, c.el);
      const uLen = Math.hypot(center[2], 0, -center[0]) || 1;
      const ux = -center[2] / uLen, uy = 0, uz = center[0] / uLen; // 東向切線
      const vx = center[1] * uz - center[2] * uy;
      const vy = center[2] * ux - center[0] * uz;
      const vz = center[0] * uy - center[1] * ux;
      const pts = c.stars.map(([dx, dy, mag, rgb]) => {
        const ox = (dx * c.scale * Math.PI) / 180;
        const oy = (dy * c.scale * Math.PI) / 180;
        const px = center[0] + ux * ox + vx * oy;
        const py = center[1] + uy * ox + vy * oy;
        const pz = center[2] + uz * ox + vz * oy;
        const len = Math.hypot(px, py, pz) || 1;
        const nx = (px / len) * 10.0, ny = (py / len) * 10.0, nz = (pz / len) * 10.0;
        constStarPos.push(nx, ny, nz);
        constStarCol.push(rgb[0], rgb[1], rgb[2]);
        const isFirstMag = mag >= 0.82;
        constStarMeta.push(isFirstMag ? (10.5 + mag * 7.5) : (4.2 + mag * 3.8), Math.random() * Math.PI * 2, isFirstMag ? 1.0 : 0.0);
        return [nx, ny, nz];
      });
      for (const [ia, ib] of c.edges) {
        const a = pts[ia], b = pts[ib];
        constLinePos.push(a[0], a[1], a[2], b[0], b[1], b[2]);
        constLineCol.push(0.62, 0.80, 1.0, 0.24, 0.62, 0.80, 1.0, 0.24);
      }
    }

    // 2. 1,750 顆真實銀道面集中分布恆星（約 52% 貼合傾斜銀河帶呈高斯分布，48% 遍布全天球）+ 星座主星
    const BG_STAR_COUNT = 1750;
    const CONST_STAR_COUNT = constStarPos.length / 3;
    const STAR_COUNT = BG_STAR_COUNT + CONST_STAR_COUNT;
    const sPos = new Float32Array(STAR_COUNT * 3);
    const sCol = new Float32Array(STAR_COUNT * 3);
    const sMeta = new Float32Array(STAR_COUNT * 3);
    const palette = [
      [0.72, 0.86, 1.00], // O/B 藍白
      [0.88, 0.94, 1.00], // A 冰白
      [1.00, 1.00, 1.00], // F 純白
      [1.00, 0.94, 0.82], // G 暖黃白
      [1.00, 0.80, 0.60], // K 橙黃
      [1.00, 0.68, 0.50]  // M 紅橙巨星
    ];
    // 傾斜銀河面正交基底（與 GL_SKY_FS 中 gNormal = normalize(0.32, 0.86, 0.39) 完全一致！）
    const gnLen = Math.hypot(0.32, 0.86, 0.39);
    const gnx = 0.32 / gnLen, gny = 0.86 / gnLen, gnz = 0.39 / gnLen;
    const g1Len = Math.hypot(gnz, 0, -gnx) || 1;
    const g1x = gnz / g1Len, g1y = 0, g1z = -gnx / g1Len;
    const g2x = gny * g1z - gnz * g1y;
    const g2y = gnz * g1x - gnx * g1z;
    const g2z = gnx * g1y - gny * g1x;

    const bhLen = Math.hypot(-0.46, 0.08, 0.88);
    const bhX = -0.46 / bhLen, bhY = 0.08 / bhLen, bhZ = 0.88 / bhLen;
    for (let i = 0; i < BG_STAR_COUNT; i++) {
      let x = 0, y = 0, z = 0;
      const inGalacticPlane = i < BG_STAR_COUNT * 0.52;
      for (let tries = 0; tries < 6; tries++) {
        if (inGalacticPlane) {
          // 模擬真實銀河盤的高斯銀緯分布
          const lon = Math.random() * Math.PI * 2;
          const gauss = (Math.random() + Math.random() + Math.random() - 1.5) * 0.38;
          const cl = Math.cos(gauss), sl = Math.sin(gauss);
          const ca = Math.cos(lon) * cl, sa = Math.sin(lon) * cl;
          x = g1x * ca + g2x * sa + gnx * sl;
          y = g1y * ca + g2y * sa + gny * sl;
          z = g1z * ca + g2z * sa + gnz * sl;
        } else {
          const u = Math.random() * 2 - 1;
          const theta = Math.random() * Math.PI * 2;
          const sr = Math.sqrt(Math.max(0, 1 - u * u));
          x = Math.cos(theta) * sr;
          y = u;
          z = Math.sin(theta) * sr;
        }
        // 避開黑洞事件視界與強重力透鏡核心
        if (x * bhX + y * bhY + z * bhZ < 0.992) break;
      }
      sPos[i * 3] = x * 10.0;
      sPos[i * 3 + 1] = y * 10.0;
      sPos[i * 3 + 2] = z * 10.0;

      // 真實天文光譜色為主，僅混入極幽微的四象限色溫差（維持整片星空的一體深邃感）
      const baseC = palette[i % palette.length];
      let tintR = 1.0, tintG = 1.0, tintB = 1.0;
      if (z < -0.25) { tintR = 0.88; tintG = 0.97; tintB = 1.0; }
      else if (x > 0.25) { tintR = 0.97; tintG = 0.88; tintB = 1.0; }
      else if (z > 0.25) { tintR = 0.86; tintG = 0.92; tintB = 1.0; }
      else if (x < -0.25) { tintR = 1.0; tintG = 0.92; tintB = 0.82; }
      sCol[i * 3] = baseC[0] * 0.82 + tintR * 0.18;
      sCol[i * 3 + 1] = baseC[1] * 0.82 + tintG * 0.18;
      sCol[i * 3 + 2] = baseC[2] * 0.82 + tintB * 0.18;

      const isBright = i < 28;
      // 冪律星等分布：大量細微真實星點＋少量亮星
      const magPow = Math.pow(Math.random(), 2.4);
      sMeta[i * 3] = isBright ? (9.5 + Math.random() * 6.5) : (1.15 + magPow * 3.1);
      sMeta[i * 3 + 1] = Math.random() * Math.PI * 2;
      sMeta[i * 3 + 2] = isBright ? 1.0 : 0.0;
    }
    sPos.set(constStarPos, BG_STAR_COUNT * 3);
    sCol.set(constStarCol, BG_STAR_COUNT * 3);
    sMeta.set(constStarMeta, BG_STAR_COUNT * 3);

    const starPosBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, starPosBuf);
    gl.bufferData(gl.ARRAY_BUFFER, sPos, gl.STATIC_DRAW);
    const starColBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, starColBuf);
    gl.bufferData(gl.ARRAY_BUFFER, sCol, gl.STATIC_DRAW);
    const starMetaBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, starMetaBuf);
    gl.bufferData(gl.ARRAY_BUFFER, sMeta, gl.STATIC_DRAW);

    const constLineCount = constLinePos.length / 3;
    const constLinePosBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, constLinePosBuf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(constLinePos), gl.STATIC_DRAW);
    const constLineColBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, constLineColBuf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(constLineCol), gl.STATIC_DRAW);

    // 3. 真實 3D 天球流星系統（劃過星座與深空的冰白／淡青流星軌跡）
    const MAX_METEORS = 4;
    const meteors = [];
    const meteorPosData = new Float32Array(MAX_METEORS * 2 * 3);
    const meteorColData = new Float32Array(MAX_METEORS * 2 * 4);
    const meteorPosBuf = gl.createBuffer();
    const meteorColBuf = gl.createBuffer();
    let nextMeteorAt = performance.now() + 1800 + Math.random() * 2400;

    function spawn3DMeteor(rotY, rotX) {
      if (meteors.length >= MAX_METEORS) return;
      // 在目前鏡頭視野附近隨機起始點生成，確保劃過天際清晰可見
      const jitterX = (Math.random() - 0.5) * 1.15;
      const jitterY = 0.06 + Math.random() * 0.46;
      const rLen = Math.hypot(jitterX, jitterY, -1.0);
      const rx = jitterX / rLen, ry = jitterY / rLen, rz = -1.0 / rLen;
      // 反向旋轉回世界天球座標
      const cx = Math.cos(-rotX), sx = Math.sin(-rotX);
      const y1 = cx * ry - sx * rz, z1 = sx * ry + cx * rz;
      const cy = Math.cos(-rotY), sy = Math.sin(-rotY);
      const sx3 = cy * rx + sy * z1, sy3 = y1, sz3 = -sy * rx + cy * z1;
      // 隨機切線俯衝方向
      const side = Math.random() > 0.5 ? 1 : -1;
      let tx = -sz3 * side + (Math.random() - 0.5) * 0.35;
      let ty = -(0.45 + Math.random() * 0.45);
      let tz = sx3 * side + (Math.random() - 0.5) * 0.35;
      const dotP = tx * sx3 + ty * sy3 + tz * sz3;
      tx -= sx3 * dotP; ty -= sy3 * dotP; tz -= sz3 * dotP;
      const tLen = Math.hypot(tx, ty, tz) || 1;
      meteors.push({
        sx: sx3, sy: sy3, sz: sz3,
        tx: tx / tLen, ty: ty / tLen, tz: tz / tLen,
        ang: 0,
        speed: 0.48 + Math.random() * 0.36,
        tailLen: 0.11 + Math.random() * 0.08,
        life: 0,
        maxLife: 0.68 + Math.random() * 0.48,
        warm: Math.random() > 0.72
      });
    }

    // 快取 uniform / attribute 位置以維持 60fps 零開銷
    const skyPosLoc = gl.getAttribLocation(skyProg, 'aPos');
    const skyResLoc = gl.getUniformLocation(skyProg, 'uRes');
    const skyTimeLoc = gl.getUniformLocation(skyProg, 'uTime');
    const skyRotYLoc = gl.getUniformLocation(skyProg, 'uRotY');
    const skyRotXLoc = gl.getUniformLocation(skyProg, 'uRotX');
    const skySpinLoc = gl.getUniformLocation(skyProg, 'uSpin');

    const spLoc = gl.getAttribLocation(starProg, 'aPos');
    const scLoc = gl.getAttribLocation(starProg, 'aColor');
    const smLoc = gl.getAttribLocation(starProg, 'aMeta');
    const stProjLoc = gl.getUniformLocation(starProg, 'uProj');
    const stRotLoc = gl.getUniformLocation(starProg, 'uRot');
    const stTimeLoc = gl.getUniformLocation(starProg, 'uTime');
    const stDprLoc = gl.getUniformLocation(starProg, 'uDpr');
    const stSpinLoc = gl.getUniformLocation(starProg, 'uSpin');

    const lnPosLoc = lineProg ? gl.getAttribLocation(lineProg, 'aPos') : -1;
    const lnColLoc = lineProg ? gl.getAttribLocation(lineProg, 'aColor') : -1;
    const lnProjLoc = lineProg ? gl.getUniformLocation(lineProg, 'uProj') : null;
    const lnRotLoc = lineProg ? gl.getUniformLocation(lineProg, 'uRot') : null;
    const lnAlphaLoc = lineProg ? gl.getUniformLocation(lineProg, 'uAlphaScale') : null;

    let w = 1, h = 1;
    let dpr = Math.min(window.devicePixelRatio || 1, 1.35);
    let targetRotY = 0.0, targetRotX = 0.24, targetSpin = 0.0;
    let curRotY = 0.0, curRotX = 0.24, curSpin = 0.0;
    let running = true;
    const fovRad = 2.0 * Math.atan(0.72);

    function resize() {
      w = Math.max(1, canvas.clientWidth || window.innerWidth);
      h = Math.max(1, canvas.clientHeight || window.innerHeight);
      dpr = Math.min(window.devicePixelRatio || 1, 1.35);
      canvas.width = Math.floor(w * dpr);
      canvas.height = Math.floor(h * dpr);
      gl.viewport(0, 0, canvas.width, canvas.height);
    }
    resize();
    window.addEventListener('resize', resize);
    window.addEventListener('orientationchange', resize);
    if (window.visualViewport) window.visualViewport.addEventListener('resize', resize);

    const startTime = performance.now();
    let last = startTime;
    function frame(now) {
      if (!running) return;
      if (gl.isContextLost && gl.isContextLost()) {
        requestAnimationFrame(frame);
        return;
      }
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      const tSec = ((now - startTime) * 0.001) % 3600;

      // 絲滑阻尼追蹤神經球旋轉角與轉動速度
      const ease = Math.min(1, dt * 11.5);
      curRotY += (targetRotY - curRotY) * ease;
      curRotX += (targetRotX - curRotX) * ease;
      curSpin += (targetSpin - curSpin) * Math.min(1, dt * 6.5);
      targetSpin *= 0.88;

      // Pass A: 360° 全景動態星海與四大宇宙星域（不透明鋪底）
      gl.disable(gl.DEPTH_TEST);
      gl.disable(gl.CULL_FACE);
      gl.disable(gl.BLEND);
      gl.useProgram(skyProg);
      gl.uniform2f(skyResLoc, canvas.width, canvas.height);
      gl.uniform1f(skyTimeLoc, tSec);
      gl.uniform1f(skyRotYLoc, curRotY);
      gl.uniform1f(skyRotXLoc, curRotX);
      gl.uniform1f(skySpinLoc, curSpin);

      gl.bindBuffer(gl.ARRAY_BUFFER, quadBuf);
      gl.enableVertexAttribArray(skyPosLoc);
      gl.vertexAttribPointer(skyPosLoc, 2, gl.FLOAT, false, 0, 0);
      gl.drawArrays(gl.TRIANGLES, 0, 6);
      gl.disableVertexAttribArray(skyPosLoc);

      // Pass B1: 8 座真實星座細緻星圖連線（幽微星圖呼吸光澤，位於恆星底層）
      const aspect = w / Math.max(1, h);
      const proj = mat4Perspective(fovRad, aspect, 0.1, 30.0);
      const rot = mat4Mul(mat4RotX(curRotX), mat4RotY(curRotY));
      gl.enable(gl.BLEND);
      gl.blendFunc(gl.SRC_ALPHA, gl.ONE);

      if (lineProg && constLineCount > 0) {
        gl.useProgram(lineProg);
        gl.uniformMatrix4fv(lnProjLoc, false, proj);
        gl.uniformMatrix4fv(lnRotLoc, false, rot);
        gl.uniform1f(lnAlphaLoc, 0.72 + 0.22 * Math.sin(tSec * 0.7) + curSpin * 0.28);

        gl.bindBuffer(gl.ARRAY_BUFFER, constLinePosBuf);
        gl.enableVertexAttribArray(lnPosLoc);
        gl.vertexAttribPointer(lnPosLoc, 3, gl.FLOAT, false, 0, 0);

        gl.bindBuffer(gl.ARRAY_BUFFER, constLineColBuf);
        gl.enableVertexAttribArray(lnColLoc);
        gl.vertexAttribPointer(lnColLoc, 4, gl.FLOAT, false, 0, 0);

        gl.drawArrays(gl.LINES, 0, constLineCount);
        gl.disableVertexAttribArray(lnPosLoc);
        gl.disableVertexAttribArray(lnColLoc);
      }

      // Pass B2: 與全景穹頂像素級鎖定的真實銀道面恆星群＋8 座星座主星
      gl.useProgram(starProg);
      gl.uniformMatrix4fv(stProjLoc, false, proj);
      gl.uniformMatrix4fv(stRotLoc, false, rot);
      gl.uniform1f(stTimeLoc, tSec);
      gl.uniform1f(stDprLoc, dpr);
      gl.uniform1f(stSpinLoc, curSpin);

      gl.bindBuffer(gl.ARRAY_BUFFER, starPosBuf);
      gl.enableVertexAttribArray(spLoc);
      gl.vertexAttribPointer(spLoc, 3, gl.FLOAT, false, 0, 0);

      gl.bindBuffer(gl.ARRAY_BUFFER, starColBuf);
      gl.enableVertexAttribArray(scLoc);
      gl.vertexAttribPointer(scLoc, 3, gl.FLOAT, false, 0, 0);

      gl.bindBuffer(gl.ARRAY_BUFFER, starMetaBuf);
      gl.enableVertexAttribArray(smLoc);
      gl.vertexAttribPointer(smLoc, 3, gl.FLOAT, false, 0, 0);

      gl.drawArrays(gl.POINTS, 0, STAR_COUNT);
      gl.disableVertexAttribArray(spLoc);
      gl.disableVertexAttribArray(scLoc);
      gl.disableVertexAttribArray(smLoc);

      // Pass B3: 3D 天球流星雨軌跡（保留經典流星設計並融入 360° 全景星空）
      if (now >= nextMeteorAt) {
        spawn3DMeteor(curRotY, curRotX);
        nextMeteorAt = now + 2600 + Math.random() * 3400;
      }
      if (lineProg && meteors.length > 0) {
        let mVerts = 0;
        for (let i = meteors.length - 1; i >= 0; i--) {
          const m = meteors[i];
          m.life += dt;
          m.ang += m.speed * dt;
          if (m.life >= m.maxLife) {
            meteors.splice(i, 1);
            continue;
          }
          const prog = m.life / m.maxLife;
          const fade = Math.sin(prog * Math.PI);
          const headA = m.ang;
          const tailA = Math.max(0, m.ang - m.tailLen * (0.45 + 0.55 * fade));
          const ch = Math.cos(headA), sh = Math.sin(headA);
          const ct = Math.cos(tailA), st = Math.sin(tailA);
          const R = 9.85;
          const hx3 = (m.sx * ch + m.tx * sh) * R;
          const hy3 = (m.sy * ch + m.ty * sh) * R;
          const hz3 = (m.sz * ch + m.tz * sh) * R;
          const tx3 = (m.sx * ct + m.tx * st) * R;
          const ty3 = (m.sy * ct + m.ty * st) * R;
          const tz3 = (m.sz * ct + m.tz * st) * R;

          const pOff = mVerts * 3;
          meteorPosData[pOff] = tx3; meteorPosData[pOff + 1] = ty3; meteorPosData[pOff + 2] = tz3;
          meteorPosData[pOff + 3] = hx3; meteorPosData[pOff + 4] = hy3; meteorPosData[pOff + 5] = hz3;

          const cOff = mVerts * 4;
          const cr = m.warm ? 1.0 : 0.78;
          const cg = m.warm ? 0.92 : 0.95;
          const cb = m.warm ? 0.78 : 1.0;
          meteorColData[cOff] = cr; meteorColData[cOff + 1] = cg; meteorColData[cOff + 2] = cb; meteorColData[cOff + 3] = 0.0;
          meteorColData[cOff + 4] = 1.0; meteorColData[cOff + 5] = 0.99; meteorColData[cOff + 6] = 1.0; meteorColData[cOff + 7] = Math.min(1, fade * 1.15);
          mVerts += 2;
        }
        if (mVerts > 0) {
          gl.useProgram(lineProg);
          gl.uniformMatrix4fv(lnProjLoc, false, proj);
          gl.uniformMatrix4fv(lnRotLoc, false, rot);
          gl.uniform1f(lnAlphaLoc, 1.0);

          gl.bindBuffer(gl.ARRAY_BUFFER, meteorPosBuf);
          gl.bufferData(gl.ARRAY_BUFFER, meteorPosData.subarray(0, mVerts * 3), gl.DYNAMIC_DRAW);
          gl.enableVertexAttribArray(lnPosLoc);
          gl.vertexAttribPointer(lnPosLoc, 3, gl.FLOAT, false, 0, 0);

          gl.bindBuffer(gl.ARRAY_BUFFER, meteorColBuf);
          gl.bufferData(gl.ARRAY_BUFFER, meteorColData.subarray(0, mVerts * 4), gl.DYNAMIC_DRAW);
          gl.enableVertexAttribArray(lnColLoc);
          gl.vertexAttribPointer(lnColLoc, 4, gl.FLOAT, false, 0, 0);

          gl.drawArrays(gl.LINES, 0, mVerts);
          gl.disableVertexAttribArray(lnPosLoc);
          gl.disableVertexAttribArray(lnColLoc);
        }
      }

      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);

    return {
      setAngles(rotY, rotX, spinSpeed, immediate) {
        targetRotY = rotY;
        targetRotX = rotX;
        if (immediate) {
          curRotY = rotY;
          curRotX = rotX;
          curSpin = 0;
          targetSpin = 0;
        } else if (spinSpeed != null) {
          targetSpin = Math.min(1.0, Math.max(targetSpin, spinSpeed));
        }
      },
      stop() {
        running = false;
        window.removeEventListener('resize', resize);
        window.removeEventListener('orientationchange', resize);
        if (window.visualViewport) window.visualViewport.removeEventListener('resize', resize);
      }
    };
  }

  function buildUvSphere(latBands, lonBands) {
    const positions = [];
    const indices = [];
    for (let lat = 0; lat <= latBands; lat++) {
      const theta = (lat * Math.PI) / latBands;
      const sinT = Math.sin(theta), cosT = Math.cos(theta);
      for (let lon = 0; lon <= lonBands; lon++) {
        const phi = (lon * 2 * Math.PI) / lonBands;
        positions.push(Math.cos(phi) * sinT, cosT, Math.sin(phi) * sinT);
      }
    }
    for (let lat = 0; lat < latBands; lat++) {
      for (let lon = 0; lon < lonBands; lon++) {
        const a = lat * (lonBands + 1) + lon;
        const b = a + lonBands + 1;
        indices.push(a, a + 1, b, b, a + 1, b + 1);
      }
    }
    return { positions: new Float32Array(positions), indices: new Uint16Array(indices) };
  }

  class OrbitalCosmos3D {
    constructor(glCanvas, opts = {}) {
      this.canvas = glCanvas;
      this.labelCanvas = opts.labelCanvas || null;
      this.labelCtx = this.labelCanvas ? this.labelCanvas.getContext('2d') : null;
      this.mini = !!opts.mini;
      this.horizon = !!opts.horizon;
      this.activePage = opts.activePage || '';
      this.hasDynamicSky = !!opts.hasDynamicSky;
      this.dynamicTint = !!opts.dynamicTint;
      this.onRotate = typeof opts.onRotate === 'function' ? opts.onRotate : null;
      this.tint = opts.tint || [0.42, 0.90, 1.0];
      this.satLayer = opts.satLayer || null;
      this.stageEl = opts.stageEl || glCanvas.parentElement;
      this.dpr = Math.min(window.devicePixelRatio || 1, 2);
      this.w = 1;
      this.h = 1;

      this.rotY = opts.initialRotY != null ? opts.initialRotY : (this.horizon ? 0.0 : 0.0);
      this.rotX = opts.initialRotX != null ? opts.initialRotX : (this.horizon ? 0.34 : 0.24);
      this._prevRotY = this.rotY;
      this._prevRotX = this.rotX;
      this.globeAutoSpin = 0;   // 主頁神經球獨立自轉累積角
      this.orbitPhase = 0;      // 主頁四張衛星分頁公轉累積角
      this.orbitSpeedScale = 1; // 滑鼠停駐卡片時平滑降速方便點擊
      this._planetPointerDown = false;
      this.velY = 0;
      this.velX = 0;
      this.targetRotY = null;
      this.dragging = false;
      this.dragMoved = 0;
      this.dragX = 0;
      this.dragY = 0;
      this.running = true;

      this.camDist = this.horizon ? 1.92 : (this.mini ? 3.55 : 4.65);
      this.rOrb = 1.66;
      this.responsiveScale = 1.0;
      this.transitionLock = null;
      this.offsetX = this.horizon ? 0.56 : 0.0;
      this.offsetY = this.horizon ? -1.24 : 0.0;
      this.fovRad = (this.mini ? 44 : 42) * Math.PI / 180;

      this.nodes = [];
      this.satEls = [];
      this._cleanups = [];
      this._loc = null;
      activeCosmosInstances.add(this);
      this.gl = glCanvas.getContext('webgl', { alpha: true, antialias: true, powerPreference: 'high-performance' })
        || glCanvas.getContext('experimental-webgl', { alpha: true, antialias: true });
      const onContextLost = (e) => { e.preventDefault(); };
      glCanvas.addEventListener('webglcontextlost', onContextLost);
      this._cleanups.push(() => glCanvas.removeEventListener('webglcontextlost', onContextLost));

      this._buildNodes();
      if (this.gl) this._initGL();
      if (!this.mini && this.satLayer) this._buildSatCards();
      this._bindEvents();
      this.resize();

      this._startTime = performance.now();
      this._last = this._startTime;
      this._loop = this._loop.bind(this);
      requestAnimationFrame(this._loop);
    }

    turnBy(deltaRad) {
      this._dockRevealUntil = performance.now() + 2600;
      if (this.transitionLock) return;
      this.velY = 0;
      const base = this.targetRotY != null ? this.targetRotY : this.rotY;
      this.targetRotY = base + deltaRad;
    }

    resetTransitionLock() {
      this.transitionLock = null;
      this.dragging = false;
      this._planetPointerDown = false;
      this.velY = 0;
      this.velX = 0;
      this.resize();
    }

    /** 鎖定被點擊的子分頁：無論目前位於哪個角度，先平滑轉正至鏡頭正前方，再執行無縫全螢幕彈出放大。 */
    focusAndZoomToCard(item, onAligned) {
      if (this.transitionLock || activePageTransition) return;
      activePageTransition = true;
      this.dragging = false;
      this.velY = 0;
      this.velX = 0;
      this.targetRotY = null;

      if (prefersReducedMotion()) {
        onAligned(item);
        return;
      }

      if (this.horizon) {
        const curTheta = item.horizonAngle - this.rotY + 0.36;
        const deltaTheta = shortestAngleDelta(curTheta, 0);
        // theta = horizonAngle - rotY + 0.36 -> 要讓 theta 變 0，rotY 需減去 deltaTheta
        const targetRotY = this.rotY - deltaTheta;
        const dist = Math.abs(deltaTheta);
        const duration = Math.round(240 + Math.min(1, dist / Math.PI) * 180);
        this.transitionLock = {
          item,
          startTime: performance.now(),
          duration,
          startRotY: this.rotY,
          targetRotY,
          startRotX: this.rotX,
          targetRotX: 0.30,
          done: false,
          onAligned
        };
      } else {
        const curTheta = item.def.baseAngle + this.rotY + this.orbitPhase;
        const deltaTheta = shortestAngleDelta(curTheta, 0);
        const targetRotY = this.rotY + deltaTheta;
        const dist = Math.abs(deltaTheta);
        const duration = Math.round(280 + Math.min(1, dist / Math.PI) * 240);
        this.transitionLock = {
          item,
          startTime: performance.now(),
          duration,
          startRotY: this.rotY,
          targetRotY,
          startRotX: this.rotX,
          targetRotX: 0.04,
          done: false,
          onAligned
        };
      }
    }

    _buildNodes() {
      const N = this.horizon ? 140 : (this.mini ? 40 : 104);
      const golden = Math.PI * (3 - Math.sqrt(5));
      const allIdx = [];
      const now0 = performance.now();
      for (let i = 0; i < N; i++) {
        const y = 1 - (i / (N - 1)) * 2;
        const r = Math.sqrt(Math.max(0, 1 - y * y));
        const theta = golden * i;
        const x = Math.cos(theta) * r;
        const z = Math.sin(theta) * r;
        allIdx.push(i);
        this.nodes.push({
          x, y, z,
          label: '',
          targetLabel: '',
          isUserKeyword: false,
          morphStart: 0,
          nextFlip: 0,
          flipFlash: 0
        });
      }

      // 所有節點皆可隨機承載文字（取消固定節點限制），並於執行期間持續在全體節點間動態躍遷
      const recentKws = loadRecentKeywords();
      this._userKwSet = new Set(recentKws.map(s => s.toLowerCase()));
      for (let i = allIdx.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1));
        const tmp = allIdx[i];
        allIdx[i] = allIdx[j];
        allIdx[j] = tmp;
      }
      const fillerPool = MULTILINGUAL_TOKENS.filter(t => !this._userKwSet.has(t.toLowerCase()));
      let fillerCursor = Math.floor(Math.random() * Math.max(1, fillerPool.length));
      const activeCount = Math.min(N, Math.max(recentKws.length, this.horizon ? 46 : (this.mini ? 10 : 38)));

      for (let k = 0; k < activeCount; k++) {
        const node = this.nodes[allIdx[k]];
        if (k < recentKws.length) {
          node.label = recentKws[k];
          node.targetLabel = recentKws[k];
          node.isUserKeyword = true;
          node.nextFlip = now0 + 4200 + Math.random() * 4800; // 定期隨機躍遷至其他空節點，且全場維持唯一不重複
        } else if (fillerPool.length > 0) {
          const tok = fillerPool[fillerCursor % fillerPool.length];
          fillerCursor++;
          node.label = tok;
          node.targetLabel = tok;
          node.isUserKeyword = false;
          node.nextFlip = now0 + 1800 + Math.random() * 3400;
        }
      }
    }

    _pickEmptyNode(excludeIndex) {
      const empties = [];
      for (let j = 0; j < this.nodes.length; j++) {
        if (j !== excludeIndex && !this.nodes[j].label) empties.push(j);
      }
      if (!empties.length) return null;
      return this.nodes[empties[Math.floor(Math.random() * empties.length)]];
    }

    _initGL() {
      const gl = this.gl;
      this.planetProg = createProgram(gl, GL_PLANET_VS, GL_PLANET_FS);
      this.atmoProg = createProgram(gl, GL_ATMO_VS, GL_ATMO_FS);
      this.synapseProg = createProgram(gl, GL_SYNAPSE_VS, GL_SYNAPSE_FS);
      this.particleProg = createProgram(gl, GL_PARTICLE_VS, GL_PARTICLE_FS);

      // 快取所有 Program 的 uniform / attribute 位置（避免 60fps 每幀重複查詢，並相容 Safari Metal 驅動）
      this._loc = {
        planet: this.planetProg ? {
          proj: gl.getUniformLocation(this.planetProg, 'uProj'),
          mv: gl.getUniformLocation(this.planetProg, 'uModelView'),
          time: gl.getUniformLocation(this.planetProg, 'uTime'),
          pos: gl.getAttribLocation(this.planetProg, 'aPos')
        } : null,
        atmo: this.atmoProg ? {
          proj: gl.getUniformLocation(this.atmoProg, 'uProj'),
          mv: gl.getUniformLocation(this.atmoProg, 'uModelView'),
          time: gl.getUniformLocation(this.atmoProg, 'uTime'),
          tint: gl.getUniformLocation(this.atmoProg, 'uTint'),
          pos: gl.getAttribLocation(this.atmoProg, 'aPos')
        } : null,
        synapse: this.synapseProg ? {
          proj: gl.getUniformLocation(this.synapseProg, 'uProj'),
          mv: gl.getUniformLocation(this.synapseProg, 'uModelView'),
          time: gl.getUniformLocation(this.synapseProg, 'uTime'),
          pos: gl.getAttribLocation(this.synapseProg, 'aPos'),
          phase: gl.getAttribLocation(this.synapseProg, 'aPhase'),
          seed: gl.getAttribLocation(this.synapseProg, 'aSeed')
        } : null,
        particle: this.particleProg ? {
          proj: gl.getUniformLocation(this.particleProg, 'uProj'),
          mv: gl.getUniformLocation(this.particleProg, 'uModelView'),
          dpr: gl.getUniformLocation(this.particleProg, 'uDpr'),
          pos: gl.getAttribLocation(this.particleProg, 'aPos'),
          col: gl.getAttribLocation(this.particleProg, 'aColor'),
          size: gl.getAttribLocation(this.particleProg, 'aSize')
        } : null
      };

      // 1. 高細分 3D 球體 VBO + IBO
      const sph = buildUvSphere(this.horizon ? 56 : (this.mini ? 28 : 44), this.horizon ? 72 : (this.mini ? 36 : 58));
      this.spherePosBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.spherePosBuf);
      gl.bufferData(gl.ARRAY_BUFFER, sph.positions, gl.STATIC_DRAW);
      this.sphereIdxBuf = gl.createBuffer();
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.sphereIdxBuf);
      gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, sph.indices, gl.STATIC_DRAW);
      this.sphereIdxCount = sph.indices.length;

      // 2. 3D 曲率神經突觸弧線 VBO（球面神經網絡 + 由中央神經節點延伸至外圍環繞星雲的螺旋神經橋接脈衝）
      const synPos = [];
      const synPhase = [];
      const synSeed = [];
      const nebulaAnchors = [];
      const N = this.nodes.length;
      const maxDist = this.horizon ? 0.44 : (this.mini ? 0.7 : 0.49);
      let edgeIndex = 0;
      for (let i = 0; i < N; i++) {
        let deg = 0;
        for (let j = i + 1; j < N; j++) {
          const a = this.nodes[i], b = this.nodes[j];
          const d = Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
          if (d < maxDist && deg < 4) {
            deg++;
            edgeIndex++;
            const seed = (edgeIndex * 0.6180339) % 1;
            const segs = 6;
            for (let s = 0; s < segs; s++) {
              const t0 = s / segs, t1 = (s + 1) / segs;
              const p0 = this._slerpPoint(a, b, t0, 1.036);
              const p1 = this._slerpPoint(a, b, t1, 1.036);
              synPos.push(p0.x, p0.y, p0.z, p1.x, p1.y, p1.z);
              synPhase.push(t0, t1);
              synSeed.push(seed, seed);
            }
          }
        }
      }

      // 2b. 中央神經字元網絡 ↔ 環繞星雲的神經突觸螺旋連結橋（雙向光纖脈衝穿梭其間）
      if (!this.mini) {
        const bridgeLimit = this.horizon ? 14 : 30;
        const eqCandidates = [];
        for (let i = 0; i < N; i++) {
          if (Math.abs(this.nodes[i].y) < 0.50) eqCandidates.push(this.nodes[i]);
        }
        const step = Math.max(1, Math.floor(eqCandidates.length / bridgeLimit));
        for (let idx = 0; idx < eqCandidates.length && nebulaAnchors.length < bridgeLimit; idx += step) {
          const n = eqCandidates[idx];
          const baseAng = Math.atan2(n.x, n.z);
          const armIdx = nebulaAnchors.length % 3;
          const outR = this.horizon
            ? (1.26 + ((nebulaAnchors.length * 0.618) % 1) * 0.30)
            : (1.46 + ((nebulaAnchors.length * 0.618) % 1) * 0.80);
          const outY = (Math.sin(baseAng * 2 + armIdx * 2.1) * (this.horizon ? 0.04 : 0.095))
            + (n.y * 0.14);
          const twist = (this.horizon ? 0.24 : 0.42) + (armIdx * 0.09);
          const endAng = baseAng + twist;
          const ax = Math.sin(endAng) * outR;
          const ay = outY;
          const az = Math.cos(endAng) * outR;
          nebulaAnchors.push({ x: ax, y: ay, z: az, ang: endAng, r: outR, arm: armIdx });

          edgeIndex++;
          const seed = (edgeIndex * 0.6180339) % 1;
          const inward = (nebulaAnchors.length % 2 === 1);
          const segs = 10;
          const startR = 1.042;
          const sx = n.x * startR, sy = n.y * startR, sz = n.z * startR;
          const rHoriz0 = Math.max(0.15, Math.hypot(sx, sz));
          for (let s = 0; s < segs; s++) {
            const t0 = s / segs, t1 = (s + 1) / segs;
            const evalBridge = (t) => {
              const ease = t * t * (3 - 2 * t);
              const r = rHoriz0 + (outR - rHoriz0) * ease;
              const ang = baseAng + twist * Math.pow(t, 1.18);
              const arcLift = Math.sin(t * Math.PI) * (this.horizon ? 0.04 : 0.085) * (n.y >= 0 ? 1 : -1);
              return {
                x: Math.sin(ang) * r,
                y: sy + (ay - sy) * ease + arcLift,
                z: Math.cos(ang) * r
              };
            };
            const p0 = evalBridge(t0);
            const p1 = evalBridge(t1);
            synPos.push(p0.x, p0.y, p0.z, p1.x, p1.y, p1.z);
            synPhase.push(inward ? (1 - t0) : t0, inward ? (1 - t1) : t1);
            synSeed.push(seed, seed);
          }
        }

        // 外圍星雲節點之間的環向神經突觸細絲（讓星雲環本身與中央神經網形成一體連通網路）
        nebulaAnchors.sort((a, b) => a.ang - b.ang);
        for (let i = 0; i < nebulaAnchors.length; i++) {
          const a = nebulaAnchors[i];
          const b = nebulaAnchors[(i + 1) % nebulaAnchors.length];
          let dAng = b.ang - a.ang;
          if (dAng < 0) dAng += Math.PI * 2;
          if (dAng > 0.75) continue;
          edgeIndex++;
          const seed = (edgeIndex * 0.6180339) % 1;
          const segs = 6;
          for (let s = 0; s < segs; s++) {
            const t0 = s / segs, t1 = (s + 1) / segs;
            const evalArc = (t) => {
              const ang = a.ang + dAng * t;
              const r = a.r + (b.r - a.r) * t + Math.sin(t * Math.PI) * 0.04;
              const y = a.y + (b.y - a.y) * t;
              return { x: Math.sin(ang) * r, y, z: Math.cos(ang) * r };
            };
            const p0 = evalArc(t0);
            const p1 = evalArc(t1);
            synPos.push(p0.x, p0.y, p0.z, p1.x, p1.y, p1.z);
            synPhase.push(t0, t1);
            synSeed.push(seed, seed);
          }
        }
      }

      this.synCount = synPos.length / 3;
      this.synPosBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.synPosBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(synPos), gl.STATIC_DRAW);
      this.synPhaseBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.synPhaseBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(synPhase), gl.STATIC_DRAW);
      this.synSeedBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.synSeedBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(synSeed), gl.STATIC_DRAW);

      // 3. 3D 粒子群（神經節點 + 星雲突觸錨點 + 體積感螺旋環繞星雲雲團 + 細密星塵環 + mini 衛星）
      const pPos = [], pCol = [], pSize = [];
      for (const n of this.nodes) {
        pPos.push(n.x * 1.045, n.y * 1.045, n.z * 1.045);
        pCol.push(0.58, 0.93, 1.0);
        pSize.push(this.mini ? 4.0 : 5.2);
      }
      // 外圍神經星雲錨點（標誌神經突觸匯入星雲的能量節點）
      for (const anc of nebulaAnchors) {
        pPos.push(anc.x, anc.y, anc.z);
        if (anc.arm === 1) pCol.push(0.76, 0.58, 1.0);
        else pCol.push(0.46, 0.92, 1.0);
        pSize.push(this.horizon ? 3.8 : 6.0);
      }
      // 柔和體積感螺旋星雲霧團（3 條旋臂由行星外圍自然纏繞展開，改善原本星雲單薄感）
      if (!this.mini) {
        const cloudCount = this.horizon ? 160 : 440;
        for (let i = 0; i < cloudCount; i++) {
          const arm = i % 3;
          const band = Math.pow(Math.random(), 0.82);
          const r = this.horizon
            ? (1.14 + band * 0.44)
            : (1.16 + band * 1.18);
          const spiralAng = (arm * Math.PI * 2) / 3 + (r - 1.15) * 1.35 + (Math.random() - 0.5) * (0.55 + band * 0.45);
          const ySpread = (this.horizon ? 0.06 : 0.145) * (0.45 + Math.sin(spiralAng * 2) * 0.35 + band * 0.55);
          const y = (Math.random() - 0.5) * ySpread + Math.sin(spiralAng * 2 + arm) * (this.horizon ? 0.025 : 0.055);
          pPos.push(Math.sin(spiralAng) * r, y, Math.cos(spiralAng) * r);

          // 柔和低亮度疊加色票（青藍／星雲電光藍／極光紫／微金星塵），避免加法混合過曝死白
          const huePick = (arm + (Math.random() > 0.72 ? 1 : 0)) % 3;
          const lum = (this.horizon ? 0.065 : 0.088) + Math.random() * (this.horizon ? 0.045 : 0.065);
          if (huePick === 0) {
            pCol.push(0.24 * lum * 2.1, 0.78 * lum * 2.1, 1.00 * lum * 2.1); // 冰青星雲
          } else if (huePick === 1) {
            pCol.push(0.68 * lum * 2.1, 0.38 * lum * 2.1, 1.00 * lum * 2.1); // 極光紫星雲
          } else {
            pCol.push(0.32 * lum * 2.1, 0.56 * lum * 2.1, 1.00 * lum * 2.1); // 深邃電光藍星雲
          }
          pSize.push(this.horizon ? (9.0 + Math.random() * 11.0) : (13.0 + Math.random() * 18.0));
        }
      }
      // 細密螺旋星塵環（與星雲霧團交織，從 r=1.18 連續鋪展至外緣）
      const dustCount = this.mini ? 240 : (this.horizon ? 620 : 1750);
      for (let i = 0; i < dustCount; i++) {
        const band = Math.random();
        const r = this.horizon
          ? (1.14 + Math.pow(band, 0.88) * 0.44)
          : ((this.mini ? 1.32 : 1.16) + Math.pow(band, 0.85) * (this.mini ? 0.56 : 1.20));
        const armBias = (!this.mini && i % 2 === 0)
          ? (((i % 3) * Math.PI * 2) / 3 + (r - 1.15) * 1.35 + (Math.random() - 0.5) * 0.75)
          : (Math.random() * Math.PI * 2);
        const y = (Math.random() - 0.5) * (0.045 + band * 0.075) + Math.sin(armBias * 2) * (this.horizon ? 0.015 : 0.032);
        pPos.push(Math.sin(armBias) * r, y, Math.cos(armBias) * r);
        const pick = Math.random();
        if (pick > 0.82) pCol.push(0.98, 0.86, 0.70);      // 暖金星塵
        else if (pick > 0.56) pCol.push(0.76, 0.62, 1.0);  // 淡紫星塵
        else pCol.push(0.54, 0.90, 1.0);                   // 青藍星塵
        pSize.push(this.horizon ? (1.0 + Math.random() * 1.2) : (this.mini ? (1.4 + Math.random() * 1.8) : (1.4 + Math.random() * 2.6)));
      }
      if (this.mini) {
        for (const sat of SATELLITES_DEF) {
          const r = 1.62;
          pPos.push(Math.sin(sat.baseAngle) * r, sat.elevY * 0.5, Math.cos(sat.baseAngle) * r);
          pCol.push(sat.rgb[0], sat.rgb[1], sat.rgb[2]);
          pSize.push(11.0);
        }
      }
      this.partCount = pPos.length / 3;
      this.partPosBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.partPosBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(pPos), gl.STATIC_DRAW);
      this.partColBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.partColBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(pCol), gl.STATIC_DRAW);
      this.partSizeBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.partSizeBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(pSize), gl.STATIC_DRAW);

      // 4. 獨立的 3D 空間深空星場粒子（隨鏡頭微視差旋轉，強化真 3D 太空體積感）
      const bgPos = [], bgCol = [], bgSize = [];
      const bgN = this.mini ? 120 : 900;
      for (let i = 0; i < bgN; i++) {
        const u = Math.random() * 2 - 1;
        const t = Math.random() * Math.PI * 2;
        const sr = Math.sqrt(1 - u * u);
        const dist = 5.5 + Math.random() * 10.0;
        bgPos.push(Math.cos(t) * sr * dist, u * dist, Math.sin(t) * sr * dist);
        const cPick = i % 4;
        if (cPick === 0) bgCol.push(0.76, 0.88, 1.0);
        else if (cPick === 1) bgCol.push(1.0, 0.96, 0.88);
        else if (cPick === 2) bgCol.push(0.84, 0.78, 1.0);
        else bgCol.push(1.0, 1.0, 1.0);
        bgSize.push(1.8 + Math.random() * 3.0);
      }
      this.bgCount = bgPos.length / 3;
      this.bgPosBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.bgPosBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(bgPos), gl.STATIC_DRAW);
      this.bgColBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.bgColBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(bgCol), gl.STATIC_DRAW);
      this.bgSizeBuf = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.bgSizeBuf);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(bgSize), gl.STATIC_DRAW);
    }

    _slerpPoint(a, b, t, radius) {
      const x = a.x + (b.x - a.x) * t;
      const y = a.y + (b.y - a.y) * t;
      const z = a.z + (b.z - a.z) * t;
      const len = Math.max(1e-5, Math.hypot(x, y, z));
      return { x: (x / len) * radius, y: (y / len) * radius, z: (z / len) * radius };
    }

    _buildSatCards() {
      this.satLayer.innerHTML = '';
      const HORIZON_ANGLE = {
        search: 0,
        images: Math.PI / 2,
        sites: Math.PI,
        pages: -Math.PI / 2
      };
      this.satEls = SATELLITES_DEF.map((def, idx) => {
        const a = document.createElement('a');
        const isCurrent = this.activePage && this.activePage === def.id;
        a.className = this.horizon
          ? ('horizon-sat-card' + (isCurrent ? ' is-current' : ''))
          : 'sat-page-card';
        a.href = def.href;
        a.dataset.satId = def.id;
        a.style.setProperty('--sat-color', def.color);
        a.style.setProperty('--sat-glow', def.glow);
        if (this.horizon) {
          a.innerHTML = `
            <div class="horizon-sat-top">
              <span class="horizon-sat-dot"></span>
              <span class="horizon-sat-route">${def.urlLabel}</span>
            </div>
            <div class="horizon-sat-title">${def.title}</div>`;
        } else {
          a.innerHTML = `
            <div class="sat-card-spin">
              <div class="sat-card-face sat-card-front">
                <div class="sat-page-bar">
                  <span class="sat-dots"><i></i><i></i><i></i></span>
                  <span class="sat-url-pill">${def.urlLabel}</span>
                </div>
                <div class="sat-page-body">
                  <div class="sat-page-head">
                    <span class="sat-page-title">${def.title}</span>
                  </div>
                  <div class="sat-page-desc">${def.sub}</div>
                  <div class="sat-preview">${def.previewHtml}</div>
                </div>
              </div>
              <div class="sat-card-face sat-card-back" aria-hidden="true">
                <div class="sat-back-ring"></div>
                <div class="sat-back-title">${def.title}</div>
                <div class="sat-back-route">${def.urlLabel}</div>
              </div>
            </div>`;
        }
        const item = {
          def,
          el: a,
          spinEl: a.querySelector('.sat-card-spin'),
          horizonAngle: HORIZON_ANGLE[def.id] != null ? HORIZON_ANGLE[def.id] : 0,
          selfSpin: idx * (Math.PI * 0.48),
          hovered: false,
          hoverTiltX: 0,
          hoverTiltY: 0
        };
        a.addEventListener('pointerenter', () => {
          item.hovered = true;
        });
        a.addEventListener('pointermove', (e) => {
          const r = a.getBoundingClientRect();
          const nx = ((e.clientX - r.left) / Math.max(1, r.width) - 0.5) * 2;
          const ny = ((e.clientY - r.top) / Math.max(1, r.height) - 0.5) * 2;
          item.hoverTiltY = nx * 12;
          item.hoverTiltX = -ny * 10;
        });
        a.addEventListener('pointerleave', () => {
          item.hovered = false;
          item.hoverTiltX = 0;
          item.hoverTiltY = 0;
        });
        a.addEventListener('click', (e) => {
          if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return;
          e.preventDefault();
          if (isCurrent) {
            window.scrollTo({ top: 0, behavior: 'smooth' });
            return;
          }
          const targetUrl = buildTargetHref(def.href);
          this.focusAndZoomToCard(item, (alignedItem) => {
            launchFullscreenZoomWindow(alignedItem.el, alignedItem.def, targetUrl);
          });
        });
        this.satLayer.appendChild(a);
        return item;
      });
    }

    _hitTestHorizonPlanet(clientX, clientY) {
      const aspect = this.w / Math.max(1, this.h);
      const hx = aspect < 1.1 ? 0.18 : this.offsetX;
      const hy = this.offsetY;
      const cz = -this.camDist;
      const ndcX = (clientX / Math.max(1, this.w)) * 2 - 1;
      const ndcY = 1 - (clientY / Math.max(1, this.h)) * 2;
      const tanH = Math.tan(this.fovRad * 0.5);
      const rx = ndcX * aspect * tanH;
      const ry = ndcY * tanH;
      const rz = -1.0;
      const rLen = Math.hypot(rx, ry, rz) || 1;
      const dx = rx / rLen, dy = ry / rLen, dz = rz / rLen;
      const proj = hx * dx + hy * dy + cz * dz;
      if (proj <= 0) return false;
      const dist2 = (hx * hx + hy * hy + cz * cz) - proj * proj;
      return dist2 <= 1.12 * 1.12;
    }

    _bindEvents() {
      const listen = (target, event, handler, opts) => {
        if (!target) return;
        target.addEventListener(event, handler, opts);
        this._cleanups.push(() => target.removeEventListener(event, handler, opts));
      };
      this._onResize = () => this.resize();
      listen(window, 'resize', this._onResize);
      listen(window, 'orientationchange', this._onResize);
      if (window.visualViewport) listen(window.visualViewport, 'resize', this._onResize);
      if (typeof ResizeObserver === 'function' && this.stageEl) {
        this._ro = new ResizeObserver(() => this.resize());
        this._ro.observe(this.stageEl);
      }
      if (this.mini) return;

      if (this.horizon) {
        const isInteractiveEl = (target) => !!(target && target.closest(
          'a, button, input, select, textarea, label, form, table, article, details, summary, .card, .sat-page-card, .horizon-sat-card, .chip, .modes, header, footer, h1, h2, h3, p'
        ));
        // 子分頁：拖曳空白處可轉動地平線星球與 360° 星海；直接點擊底右星球本身則躍遷返回主頁 /
        listen(document, 'pointerdown', (e) => {
          if (this.transitionLock || activePageTransition) return;
          const awake = document.getElementById('awakening-stage');
          if (awake && awake.classList.contains('active')) return;
          if (isInteractiveEl(e.target)) return;
          this.dragging = true;
          this.dragMoved = 0;
          this._planetPointerDown = this._hitTestHorizonPlanet(e.clientX, e.clientY);
          this.targetRotY = null;
          this.dragX = e.clientX;
          this.dragY = e.clientY;
          this.velY = 0;
          this.velX = 0;
        });
        listen(window, 'pointermove', (e) => {
          if (!this.dragging) {
            const awake = document.getElementById('awakening-stage');
            if (awake && awake.classList.contains('active')) {
              document.body.style.cursor = '';
              return;
            }
            const onPlanet = !isInteractiveEl(e.target) && this._hitTestHorizonPlanet(e.clientX, e.clientY);
            document.body.style.cursor = onPlanet ? 'pointer' : '';
            return;
          }
          const dx = e.clientX - this.dragX;
          const dy = e.clientY - this.dragY;
          this.dragMoved += Math.hypot(dx, dy);
          this.rotY += dx * 0.0075;
          this.rotX = Math.max(0.14, Math.min(0.56, this.rotX + dy * 0.003));
          this.velY = dx * 0.0075;
          this.velX = dy * 0.0022;
          this.dragX = e.clientX;
          this.dragY = e.clientY;
        });
        const endDrag = (e) => {
          const wasClickOnPlanet = this.dragging && this._planetPointerDown && this.dragMoved < 6;
          this.dragging = false;
          this._planetPointerDown = false;
          if (wasClickOnPlanet && e && e.type === 'pointerup') {
            document.body.style.cursor = '';
            warpNavigate('/', 'hub', false);
          }
        };
        listen(window, 'pointerup', endDrag);
        listen(window, 'pointercancel', endDrag);

        listen(window, 'wheel', (e) => {
          const awake = document.getElementById('awakening-stage');
          if (awake && awake.classList.contains('active')) return;
          if (Math.abs(e.deltaX) > Math.abs(e.deltaY) || e.shiftKey) {
            e.preventDefault();
            this.targetRotY = null;
            const delta = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
            this.rotY += delta * 0.0028;
          }
        }, { passive: false });
        return;
      }

      if (!this.stageEl) return;

      const stage = this.stageEl;
      listen(stage, 'pointerdown', (e) => {
        if (this.transitionLock || activePageTransition) return;
        // 點擊卡片、連結或按鈕時不啟動拖曳，確保點擊任一分頁卡片 100% 立即跳轉不偏移
        if (e.target.closest('a, button, .sat-page-card')) return;
        this.dragging = true;
        this.dragMoved = 0;
        this.targetRotY = null;
        this.dragX = e.clientX;
        this.dragY = e.clientY;
        this.velY = 0;
        this.velX = 0;
      });
      listen(window, 'pointermove', (e) => {
        if (!this.dragging) return;
        const dx = e.clientX - this.dragX;
        const dy = e.clientY - this.dragY;
        this.dragMoved += Math.hypot(dx, dy);
        this.rotY += dx * 0.0085;
        this.rotX = Math.max(-0.68, Math.min(0.75, this.rotX + dy * 0.006));
        this.velY = dx * 0.0085;
        this.velX = dy * 0.0045;
        this.dragX = e.clientX;
        this.dragY = e.clientY;
      });
      const endDrag = () => { this.dragging = false; };
      listen(window, 'pointerup', endDrag);
      listen(window, 'pointercancel', endDrag);

      listen(stage, 'wheel', (e) => {
        const isUnscrolledHub = document.body.dataset.page === 'hub'
          && document.documentElement.scrollHeight <= window.innerHeight + 24;
        if (isUnscrolledHub || Math.abs(e.deltaX) > Math.abs(e.deltaY) || e.shiftKey) {
          e.preventDefault();
          this.targetRotY = null;
          const delta = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
          this.rotY += delta * 0.0028;
        }
      }, { passive: false });
    }

    resize() {
      // 使用 clientWidth/clientHeight 取得未受父層 transform:scale(...) 影響的精確佈局尺寸，避免進場縮放轉場導致座標偏移
      this.w = Math.max(1, this.canvas.clientWidth || (this.mini ? 160 : window.innerWidth));
      this.h = Math.max(1, this.canvas.clientHeight || (this.mini ? 160 : window.innerHeight));
      this.dpr = Math.min(window.devicePixelRatio || 1, 2);

      // 依視窗寬高與長寬比自動適配 3D 攝影機距離、軌道半徑與元件縮放（手機／分割視窗／筆電／4K）
      const aspect = this.w / Math.max(1, this.h);
      if (this.horizon) {
        const narrowH = Math.max(0.74, Math.min(1.0, aspect / 1.15));
        this.camDist = 1.92 / narrowH;
        this.offsetX = aspect < 0.85 ? 0.0 : (aspect < 1.15 ? 0.24 : 0.56);
        this.offsetY = aspect < 0.85 ? -1.34 : -1.24;
      } else if (!this.mini) {
        this.responsiveScale = Math.max(0.56, Math.min(1.12, Math.min(this.w / 1280, this.h / 700)));
        const narrowFactor = Math.max(0.56, Math.min(1.0, aspect / 1.38));
        this.camDist = 4.65 / narrowFactor;
        this.rOrb = aspect < 0.92 ? 1.46 : (aspect < 1.25 ? 1.56 : 1.66);
      }

      this.canvas.width = Math.floor(this.w * this.dpr);
      this.canvas.height = Math.floor(this.h * this.dpr);
      if (this.gl) this.gl.viewport(0, 0, this.canvas.width, this.canvas.height);
      if (this.labelCanvas && this.labelCtx) {
        this.labelCanvas.width = Math.floor(this.w * this.dpr);
        this.labelCanvas.height = Math.floor(this.h * this.dpr);
        this.labelCtx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
      }
    }

    _drawParticles(prog, posBuf, colBuf, sizeBuf, count, proj, mv) {
      const gl = this.gl;
      const loc = this._loc && this._loc.particle;
      if (!prog || !loc) return;
      gl.useProgram(prog);
      gl.uniformMatrix4fv(loc.proj, false, proj);
      gl.uniformMatrix4fv(loc.mv, false, mv);
      gl.uniform1f(loc.dpr, this.dpr);

      if (loc.pos >= 0) {
        gl.bindBuffer(gl.ARRAY_BUFFER, posBuf);
        gl.enableVertexAttribArray(loc.pos);
        gl.vertexAttribPointer(loc.pos, 3, gl.FLOAT, false, 0, 0);
      }
      if (loc.col >= 0) {
        gl.bindBuffer(gl.ARRAY_BUFFER, colBuf);
        gl.enableVertexAttribArray(loc.col);
        gl.vertexAttribPointer(loc.col, 3, gl.FLOAT, false, 0, 0);
      }
      if (loc.size >= 0) {
        gl.bindBuffer(gl.ARRAY_BUFFER, sizeBuf);
        gl.enableVertexAttribArray(loc.size);
        gl.vertexAttribPointer(loc.size, 1, gl.FLOAT, false, 0, 0);
      }

      gl.drawArrays(gl.POINTS, 0, count);

      if (loc.pos >= 0) gl.disableVertexAttribArray(loc.pos);
      if (loc.col >= 0) gl.disableVertexAttribArray(loc.col);
      if (loc.size >= 0) gl.disableVertexAttribArray(loc.size);
    }

    _projectToScreen(mvp, mv, x, y, z) {
      const viewP = mat4TransformVec3(mv, x, y, z);
      const clip = mat4TransformVec3(mvp, x, y, z);
      const iw = clip.w !== 0 ? (1.0 / clip.w) : 1.0;
      const ndcX = clip.x * iw;
      const ndcY = clip.y * iw;
      return {
        sx: (ndcX * 0.5 + 0.5) * this.w,
        sy: (1.0 - (ndcY * 0.5 + 0.5)) * this.h,
        vz: viewP.z,
        vx: viewP.x,
        vy: viewP.y,
        clipW: clip.w
      };
    }

    _loop(now) {
      if (!this.running) return;
      const dt = Math.min(0.05, (now - this._last) / 1000);
      this._last = now;
      const tSec = ((now - this._startTime) * 0.001) % 3600;

      let lockProgress = 0;
      if (this.transitionLock) {
        const lk = this.transitionLock;
        lockProgress = easeOutQuart((now - lk.startTime) / Math.max(1, lk.duration));
        this.rotY = lk.startRotY + (lk.targetRotY - lk.startRotY) * lockProgress;
        this.rotX = lk.startRotX + (lk.targetRotX - lk.startRotX) * lockProgress;
        if (!lk.done && (now - lk.startTime) >= lk.duration) {
          this.rotY = lk.targetRotY;
          this.rotX = lk.targetRotX;
          lockProgress = 1;
          lk.done = true;
          if (typeof lk.onAligned === 'function') {
            setTimeout(() => lk.onAligned(lk.item), 16);
          }
        }
      } else if (this.mini) {
        this.rotY += dt * 0.65;
      } else if (!this.dragging) {
        if (this.targetRotY != null) {
          const diff = this.targetRotY - this.rotY;
          this.rotY += diff * Math.min(1, dt * 8.5);
          if (Math.abs(diff) < 0.002) {
            this.rotY = this.targetRotY;
            this.targetRotY = null;
          }
        } else {
          this.rotY += this.velY;
          const minRx = this.horizon ? 0.14 : -0.68;
          const maxRx = this.horizon ? 0.56 : 0.75;
          this.rotX = Math.max(minRx, Math.min(maxRx, this.rotX + this.velX));
          this.velY *= 0.91;
          this.velX *= 0.88;
          if (Math.abs(this.velY) < 0.0002) this.velY = 0;
          if (Math.abs(this.velX) < 0.0002) this.velX = 0;
        }
      }

      if (this.onRotate) {
        const dAng = Math.hypot(this.rotY - this._prevRotY, this.rotX - this._prevRotX);
        this._prevRotY = this.rotY;
        this._prevRotX = this.rotX;
        const spinSpeed = Math.min(1.0, (dAng / Math.max(0.008, dt)) * 0.22);
        this.onRotate(this.rotY, this.rotX, spinSpeed);
      }

      if (this.dynamicTint) {
        // 隨 360° 星海方位平滑映射行星大氣層光暈（青藍 ↔ 極光紫 ↔ 電光藍 ↔ 黃金日冕）
        const cy = Math.cos(this.rotY);
        const sy = Math.sin(this.rotY);
        const wCyan = Math.max(0, cy);
        const wBlue = Math.max(0, -cy);
        const wViolet = Math.max(0, sy);
        const wGold = Math.max(0, -sy);
        const wSum = (wCyan + wBlue + wViolet + wGold) || 1;
        this.tint = [
          (wCyan * 0.36 + wViolet * 0.78 + wBlue * 0.34 + wGold * 1.00) / wSum,
          (wCyan * 0.90 + wViolet * 0.48 + wBlue * 0.66 + wGold * 0.74) / wSum,
          (wCyan * 1.00 + wViolet * 1.00 + wBlue * 1.00 + wGold * 0.28) / wSum
        ];
      }

      const hoveredAny = !this.horizon && !this.mini && this.satEls.some(it => it.hovered);
      if (!this.horizon && !this.mini) {
        // 主頁中央神經網絡球持續優雅自轉；滑鼠未拖曳、未停駐卡片且未在轉正放大時，四張衛星分頁同步公轉
        if (!this.dragging && !this.transitionLock) this.globeAutoSpin += dt * 0.24;
        const targetOrbitScale = (this.dragging || hoveredAny || this.transitionLock) ? 0.0 : 1.0;
        this.orbitSpeedScale += (targetOrbitScale - this.orbitSpeedScale) * Math.min(1, dt * 6.0);
        if (!this.transitionLock) this.orbitPhase += dt * 0.22 * this.orbitSpeedScale;
      }

      const aspect = this.w / Math.max(1, this.h);
      const proj = mat4Perspective(this.fovRad, aspect, 0.1, 60.0);
      // 響應式地平線偏移（已於 resize() 依長寬比計算）
      const hx = this.horizon ? this.offsetX : 0;
      const hy = this.horizon ? this.offsetY : 0;
      const view = mat4Translate(hx, hy, -this.camDist);
      const rot = mat4Mul(mat4RotX(this.rotX), mat4RotY(this.rotY + this.globeAutoSpin));
      const modelView = mat4Mul(view, rot);
      const mvp = mat4Mul(proj, modelView);
      // 衛星公轉專用矩陣（點擊放大時平滑將黃道傾角歸零，使目標視窗 100% 轉正面向鏡頭）
      const baseEcliptic = this.horizon ? 0.0 : 0.17;
      const eclipticTilt = this.transitionLock ? (baseEcliptic * (1 - lockProgress)) : baseEcliptic;
      const satRot = mat4Mul(mat4RotX(this.rotX), mat4Mul(mat4RotZ(eclipticTilt), mat4RotY(this.rotY + this.orbitPhase)));
      const satModelView = mat4Mul(view, satRot);
      const satMvp = mat4Mul(proj, satModelView);

      // 3D 背景星場帶較慢的視差旋轉（拖曳球體時能感受身在 3D 太空艙中）
      const bgRot = mat4Mul(mat4RotX(this.rotX * 0.35), mat4RotY(this.rotY * 0.35));
      const bgMV = mat4Mul(view, bgRot);

      if (this.gl && this.planetProg && this._loc && (!this.gl.isContextLost || !this.gl.isContextLost())) {
        const gl = this.gl;
        const pLoc = this._loc.planet;
        const sLoc = this._loc.synapse;
        const aLoc = this._loc.atmo;
        gl.clearColor(0, 0, 0, 0);
        gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
        gl.enable(gl.DEPTH_TEST);
        gl.depthFunc(gl.LEQUAL);

        // Pass 1: 3D 空間深空視差星場（horizon 或主頁已啟用全螢幕 360° 全景星海時不重複繪製）
        gl.enable(gl.BLEND);
        gl.blendFunc(gl.SRC_ALPHA, gl.ONE);
        gl.depthMask(false);
        if (!this.horizon && !this.hasDynamicSky) {
          this._drawParticles(this.particleProg, this.bgPosBuf, this.bgColBuf, this.bgSizeBuf, this.bgCount, proj, bgMV);
        }

        // Pass 2: 寫實 3D 行星本體（開啟不透明 Depth Write 實現精確物理遮擋）
        gl.disable(gl.BLEND);
        gl.depthMask(true);
        gl.enable(gl.CULL_FACE);
        gl.cullFace(gl.BACK);
        gl.useProgram(this.planetProg);
        gl.uniformMatrix4fv(pLoc.proj, false, proj);
        gl.uniformMatrix4fv(pLoc.mv, false, modelView);
        gl.uniform1f(pLoc.time, tSec);

        if (pLoc.pos >= 0) {
          gl.bindBuffer(gl.ARRAY_BUFFER, this.spherePosBuf);
          gl.enableVertexAttribArray(pLoc.pos);
          gl.vertexAttribPointer(pLoc.pos, 3, gl.FLOAT, false, 0, 0);
        }
        gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.sphereIdxBuf);
        gl.drawElements(gl.TRIANGLES, this.sphereIdxCount, gl.UNSIGNED_SHORT, 0);
        if (pLoc.pos >= 0) gl.disableVertexAttribArray(pLoc.pos);

        // Pass 3: 3D 球面曲率神經突觸弧線與流動光纖脈衝
        gl.enable(gl.BLEND);
        gl.blendFunc(gl.SRC_ALPHA, gl.ONE);
        gl.depthMask(false);
        gl.disable(gl.CULL_FACE);
        if (this.synapseProg && sLoc && this.synCount > 0) {
          gl.useProgram(this.synapseProg);
          gl.uniformMatrix4fv(sLoc.proj, false, proj);
          gl.uniformMatrix4fv(sLoc.mv, false, modelView);
          gl.uniform1f(sLoc.time, tSec);

          if (sLoc.pos >= 0) {
            gl.bindBuffer(gl.ARRAY_BUFFER, this.synPosBuf);
            gl.enableVertexAttribArray(sLoc.pos);
            gl.vertexAttribPointer(sLoc.pos, 3, gl.FLOAT, false, 0, 0);
          }
          if (sLoc.phase >= 0) {
            gl.bindBuffer(gl.ARRAY_BUFFER, this.synPhaseBuf);
            gl.enableVertexAttribArray(sLoc.phase);
            gl.vertexAttribPointer(sLoc.phase, 1, gl.FLOAT, false, 0, 0);
          }
          if (sLoc.seed >= 0) {
            gl.bindBuffer(gl.ARRAY_BUFFER, this.synSeedBuf);
            gl.enableVertexAttribArray(sLoc.seed);
            gl.vertexAttribPointer(sLoc.seed, 1, gl.FLOAT, false, 0, 0);
          }

          gl.drawArrays(gl.LINES, 0, this.synCount);
          if (sLoc.pos >= 0) gl.disableVertexAttribArray(sLoc.pos);
          if (sLoc.phase >= 0) gl.disableVertexAttribArray(sLoc.phase);
          if (sLoc.seed >= 0) gl.disableVertexAttribArray(sLoc.seed);
        }

        // Pass 4: 3D 螺旋星雲雲團、星塵環與神經節點（硬體 Depth Test 自動被 3D 行星前後遮擋！）
        this._drawParticles(this.particleProg, this.partPosBuf, this.partColBuf, this.partSizeBuf, this.partCount, proj, modelView);

        // Pass 5: 外球殼 3D 物理體積大氣散射（瑞利＋米氏光學深度積分、流動平流層氣流與極光幕）
        if (this.atmoProg && aLoc) {
          gl.enable(gl.CULL_FACE);
          gl.cullFace(gl.BACK);
          gl.useProgram(this.atmoProg);
          gl.uniformMatrix4fv(aLoc.proj, false, proj);
          gl.uniformMatrix4fv(aLoc.mv, false, modelView);
          gl.uniform1f(aLoc.time, tSec);
          gl.uniform3fv(aLoc.tint, this.tint);
          if (aLoc.pos >= 0) {
            gl.bindBuffer(gl.ARRAY_BUFFER, this.spherePosBuf);
            gl.enableVertexAttribArray(aLoc.pos);
            gl.vertexAttribPointer(aLoc.pos, 3, gl.FLOAT, false, 0, 0);
          }
          gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.sphereIdxBuf);
          gl.drawElements(gl.TRIANGLES, this.sphereIdxCount, gl.UNSIGNED_SHORT, 0);
          if (aLoc.pos >= 0) gl.disableVertexAttribArray(aLoc.pos);
        }
        gl.depthMask(true);
      }

      // 同步層 A：放大版高清 3D 球面多國語言＋最近搜尋關鍵字文字（文字作為神經網絡球主體，背面自動遮蔽）
      if (this.labelCtx) {
        const lctx = this.labelCtx;
        lctx.clearRect(0, 0, this.w, this.h);
        lctx.textAlign = 'center';
        lctx.textBaseline = 'middle';
        lctx.lineJoin = 'round';

        // 多國語言變換文字＋跨頁唯一最近搜尋關鍵字（在全體節點間動態隨機躍遷出現，不綁定固定節點）
        for (let i = 0; i < this.nodes.length; i++) {
          const n = this.nodes[i];
          if (!n.label) continue;
          if (now >= n.nextFlip) {
            const dest = this._pickEmptyNode(i);
            if (n.isUserKeyword) {
              if (dest) {
                dest.label = n.label;
                dest.targetLabel = n.label;
                dest.isUserKeyword = true;
                dest.morphStart = now;
                dest.flipFlash = 1.0;
                dest.nextFlip = now + 4500 + Math.random() * 4800;
                n.label = '';
                n.targetLabel = '';
                n.isUserKeyword = false;
                n.morphStart = 0;
                n.flipFlash = 0;
                continue;
              } else {
                n.nextFlip = now + 4500 + Math.random() * 4800;
              }
            } else {
              let pick = MULTILINGUAL_TOKENS[Math.floor(Math.random() * MULTILINGUAL_TOKENS.length)];
              if (this._userKwSet && this._userKwSet.has(pick.toLowerCase())) {
                pick = MULTILINGUAL_TOKENS[(i * 11 + 3) % MULTILINGUAL_TOKENS.length];
              }
              if (dest) {
                dest.label = pick;
                dest.targetLabel = pick;
                dest.isUserKeyword = false;
                dest.morphStart = now;
                dest.flipFlash = 1.0;
                dest.nextFlip = now + 2200 + Math.random() * 3400;
                n.label = '';
                n.targetLabel = '';
                n.morphStart = 0;
                n.flipFlash = 0;
                continue;
              } else {
                n.targetLabel = pick;
                n.morphStart = now;
                n.nextFlip = now + 2200 + Math.random() * 3400;
                n.flipFlash = 1.0;
              }
            }
          }
          if (n.flipFlash > 0) n.flipFlash = Math.max(0, n.flipFlash - dt * 2.2);

          // 380ms 字元逐字解碼收斂
          let displayText = n.targetLabel || n.label;
          if (n.morphStart > 0) {
            const mp = (now - n.morphStart) / 380;
            if (mp >= 1) {
              n.label = n.targetLabel;
              n.morphStart = 0;
              displayText = n.label;
            } else {
              const tgt = n.targetLabel;
              const locked = Math.floor(mp * tgt.length);
              let buf = '';
              for (let k = 0; k < tgt.length; k++) {
                buf += k < locked ? tgt[k] : CIPHER_GLYPHS[(i + k + Math.floor(now / 45)) % CIPHER_GLYPHS.length];
              }
              displayText = buf;
            }
          }

          // 依精確視空間法線與視線夾角判斷球面地平線可見性（相容置中球體與底右偏移地平線）
          const vn = mat4TransformVec3(rot, n.x, n.y, n.z);
          const vx = hx + vn.x;
          const vy = hy + vn.y;
          const vz = -this.camDist + vn.z;
          const vlen = Math.hypot(vx, vy, vz) || 1;
          const vdot = -(vn.x * vx + vn.y * vy + vn.z * vz) / vlen;
          if (vdot < 0.08) continue;

          const p = this._projectToScreen(mvp, modelView, n.x * 1.09, n.y * 1.09, n.z * 1.09);
          if (p.sx < -70 || p.sx > this.w + 70 || p.sy < -60 || p.sy > this.h + 60) continue;
          const facing = Math.min(1, (vdot - 0.08) / 0.92);
          const fontViewportScale = Math.max(0.64, Math.min(1.10, Math.min(this.w, this.h) / 680));
          const kwBoost = n.isUserKeyword ? 2.6 : 0;
          const fontSize = ((this.horizon ? (12.8 + facing * 8.2) : (14.2 + facing * 11.4)) + kwBoost) * fontViewportScale;
          lctx.font = fontForToken(n.targetLabel || n.label, fontSize, n.isUserKeyword || facing > 0.42);
          const alpha = this.horizon
            ? (0.24 + facing * 0.68)
            : (n.isUserKeyword ? (0.48 + facing * 0.52) : (0.30 + facing * 0.70));

          // 柔暗描邊讓文字在發光大氣層與雲帶前依舊銳利成為主體
          lctx.strokeStyle = `rgba(2, 6, 18, ${(alpha * 0.78).toFixed(2)})`;
          lctx.lineWidth = n.isUserKeyword ? 3.8 : 3.0;
          lctx.strokeText(displayText, p.sx, p.sy);

          if (n.isUserKeyword) {
            lctx.shadowColor = 'rgba(253, 224, 71, 0.85)';
            lctx.shadowBlur = facing > 0.45 ? 16 : 9;
            lctx.fillStyle = `rgba(255, 248, 206, ${alpha.toFixed(2)})`;
          } else {
            if (facing > 0.46) {
              lctx.shadowColor = n.flipFlash > 0.15 ? 'rgba(255, 236, 165, 0.92)' : 'rgba(92, 225, 230, 0.82)';
              lctx.shadowBlur = n.flipFlash > 0.15 ? 14 : 10;
            }
            lctx.fillStyle = n.flipFlash > 0.15
              ? `rgba(255, 248, 212, ${alpha.toFixed(2)})`
              : `rgba(234, 250, 255, ${alpha.toFixed(2)})`;
          }
          lctx.fillText(displayText, p.sx, p.sy);
          lctx.shadowBlur = 0;
        }
      }

      // 同步層 B：四張真 3D 透視玻璃子分頁（主頁繞 3D 地球前後物理遮擋；子分頁沿底右星球地平線 3D 環繞切換）
      if (!this.mini && this.satEls.length) {
        if (this.horizon) {
          const isNarrow = this.w < 780;
          const rx = isNarrow ? Math.min(this.w * 0.31, 185) : Math.min(this.w * 0.21, 265);
          const ry = isNarrow ? 32 : 44;
          const orbitCx = isNarrow ? (this.w * 0.5) : (this.w - Math.min(this.w * 0.27, 345));
          const orbitCy = this.h - (isNarrow ? 88 : 98);
          const padX = isNarrow ? 64 : 88;
          const padY = 42;
          // 卡片轉到內容區（搜尋結果、表單）上方時淡出並讓滑鼠穿透；按 ◀ ▶ 或滑到控制鈕上時暫時完整顯示
          const revealDock = performance.now() < (this._dockRevealUntil || 0) || this.satEls.some(it => it.hovered);
          if (!this._contentEls) this._contentEls = document.querySelectorAll('main > section');
          const contentRects = revealDock ? [] : Array.from(this._contentEls, el => el.getBoundingClientRect());
          for (const item of this.satEls) {
            const isTarget = !!(this.transitionLock && this.transitionLock.item === item);
            const isOtherLocked = !!(this.transitionLock && this.transitionLock.item !== item);
            const theta = item.horizonAngle - this.rotY + 0.36;
            const sinT = Math.sin(theta);
            const cosT = Math.cos(theta);
            const depthNorm = (cosT + 1) * 0.5;
            const rawX = orbitCx + sinT * rx;
            const rawY = orbitCy + cosT * ry - sinT * 10;
            let cxCard = Math.max(padX, Math.min(this.w - padX, rawX));
            let cyCard = Math.max(padY, Math.min(this.h - padY, rawY));
            let cardScale = 0.80 + depthNorm * 0.26;
            let yaw = -sinT * 18 + (this.transitionLock ? 0 : item.hoverTiltY);
            let pitch = this.transitionLock ? 0 : item.hoverTiltX;
            let bright = 0.78 + depthNorm * 0.26;
            let op = 0.72 + depthNorm * 0.28;

            if (isTarget) {
              // 點擊底右環繞卡時，轉正並微微上浮朝螢幕中央聚焦準備彈出全螢幕
              cxCard = cxCard + (this.w * 0.5 - cxCard) * lockProgress * 0.48;
              cyCard = cyCard + (this.h * 0.5 - cyCard) * lockProgress * 0.42;
              cardScale *= (1 + lockProgress * 0.28);
              yaw *= (1 - lockProgress);
              pitch *= (1 - lockProgress);
              bright = 1.0 + lockProgress * 0.14;
              op = 1.0;
            } else if (isOtherLocked) {
              op *= (1 - lockProgress * 0.75);
              cardScale *= (1 - lockProgress * 0.10);
            }

            const hw = 80 * cardScale, hh = 32 * cardScale;
            const coversContent = !isTarget && !this.transitionLock && contentRects.some(r =>
              cxCard + hw > r.left && cxCard - hw < r.right && cyCard + hh > r.top && cyCard - hh < r.bottom);
            item.contentFade = (item.contentFade == null ? 1 : item.contentFade) + ((coversContent ? 0.12 : 1) - (item.contentFade == null ? 1 : item.contentFade)) * 0.18;
            op *= item.contentFade;
            item.el.style.pointerEvents = coversContent ? 'none' : '';

            item.el.style.transform =
              `translate3d(${cxCard.toFixed(1)}px, ${cyCard.toFixed(1)}px, 0) translate(-50%, -50%) perspective(900px) rotateY(${yaw.toFixed(1)}deg) rotateX(${pitch.toFixed(1)}deg) scale(${cardScale.toFixed(3)})`;
            item.el.style.opacity = op.toFixed(2);
            item.el.style.filter = `brightness(${bright.toFixed(2)})`;
            item.el.style.zIndex = isTarget ? '70' : String(42 + Math.round(depthNorm * 14));
          }
        } else {
          const rOrb = this.rOrb;
          const tiltXDeg = -(this.rotX * 180) / Math.PI;
          const eclipticDeg = -(eclipticTilt * 180) / Math.PI;
          const marginX = Math.max(44, Math.min(92, this.w * 0.08));
          const marginY = Math.max(54, Math.min(90, this.h * 0.11));
          for (let sIdx = 0; sIdx < this.satEls.length; sIdx++) {
            const item = this.satEls[sIdx];
            const def = item.def;
            const isTarget = !!(this.transitionLock && this.transitionLock.item === item);
            const isOtherLocked = !!(this.transitionLock && this.transitionLock.item !== item);

            const x3 = Math.sin(def.baseAngle) * rOrb;
            const y3 = isTarget ? (def.elevY * (1 - lockProgress)) : def.elevY;
            const z3 = Math.cos(def.baseAngle) * rOrb;
            const p = this._projectToScreen(satMvp, satModelView, x3, y3, z3);
            const relZ = p.vz + this.camDist; // > 0 在球體前方，< 0 在球體後方！
            const depthNorm = Math.max(0, Math.min(1, (relZ + rOrb) / (rOrb * 2)));

            let cxCard = Math.max(marginX, Math.min(this.w - marginX, p.sx));
            let cyCard = Math.max(marginY, Math.min(this.h - marginY, p.sy));
            if (isTarget) {
              cxCard = cxCard + (this.w * 0.5 - cxCard) * lockProgress * 0.85;
              cyCard = cyCard + (this.h * 0.5 - cyCard) * lockProgress * 0.85;
            }

            // 沿傾斜黃道圓環切面 360° 自然包圍中央神經網絡球；點擊時目標視窗先平滑轉回正面（0°）準備彈出全螢幕
            const theta = def.baseAngle + this.rotY + this.orbitPhase;
            const normalizedTheta = shortestAngleDelta(0, theta);
            const tangentYawDeg = isTarget
              ? ((normalizedTheta * 180) / Math.PI) * (1 - lockProgress * 0.88)
              : (theta * 180) / Math.PI;
            const isBackFacing = !isTarget && Math.cos(theta) < -0.02;

            let cardScale = (0.78 + depthNorm * 0.30) * (item.hovered && !this.transitionLock ? 1.04 : 1.0);
            const isFront = isTarget ? (relZ >= -0.06 || lockProgress > 0.35) : (relZ >= -0.06);
            const hoverPitch = (item.hovered && !this.transitionLock) ? item.hoverTiltX * 0.35 : 0;
            const hoverYaw = (item.hovered && !this.transitionLock) ? item.hoverTiltY * 0.35 : 0;
            let depthBlur = isFront ? 0 : ((1 - depthNorm) * 1.4);
            let bright = 0.72 + depthNorm * 0.34;
            let op = 0.58 + depthNorm * 0.42;

            if (isTarget) {
              cardScale *= (1 + lockProgress * 0.14);
              depthBlur = 0;
              bright = 1.0 + lockProgress * 0.12;
              op = 1.0;
            } else if (isOtherLocked) {
              op *= (1 - lockProgress * 0.76);
              cardScale *= (1 - lockProgress * 0.12);
              depthBlur += lockProgress * 3.0;
            }

            item.el.style.transform =
              `translate3d(${cxCard.toFixed(1)}px, ${cyCard.toFixed(1)}px, 0) translate(-50%, -50%) scale(${cardScale.toFixed(3)})`;
            if (item.spinEl) {
              const rxDeg = isTarget ? ((tiltXDeg) * (1 - lockProgress)) : (tiltXDeg + hoverPitch);
              const rzDeg = isTarget ? (eclipticDeg * (1 - lockProgress)) : eclipticDeg;
              item.spinEl.style.transform =
                `perspective(980px) rotateX(${rxDeg.toFixed(1)}deg) rotateZ(${rzDeg.toFixed(1)}deg) rotateY(${(tangentYawDeg + hoverYaw).toFixed(1)}deg)`;
              item.spinEl.classList.toggle('is-back-facing', isBackFacing);
              item.spinEl.style.setProperty('--curve-light', `${(50 - Math.sin(theta) * 32).toFixed(1)}%`);
            }
            item.el.style.opacity = op.toFixed(2);
            item.el.style.filter = depthBlur > 0.15
              ? `blur(${depthBlur.toFixed(2)}px) brightness(${bright.toFixed(2)})`
              : `brightness(${bright.toFixed(2)})`;
            item.el.style.zIndex = isTarget
              ? '32'
              : (isFront ? String(12 + Math.round(depthNorm * 7)) : String(2 + Math.round(depthNorm * 2)));
          }
        }
      }

      requestAnimationFrame(this._loop);
    }

    stop() {
      this.running = false;
      activeCosmosInstances.delete(this);
      while (this._cleanups.length) {
        const fn = this._cleanups.pop();
        try { fn(); } catch (_) {}
      }
      if (this._ro) {
        this._ro.disconnect();
        this._ro = null;
      }
    }
  }

  /* =====================================================================
     3. DSH 極簡啟動 → 星際穿越＋打字機歡迎詞 → 正面雙眸睜開右眼傳送門 → 星際抵達
        1. 待機畫面：純淨 DSH 深空終端（不顯示人物），未連上顯示「系統尚未啟動」
        2. 連線後：編碼亂碼切換為「已成功連上系統」→ 左側面板淡出，立即展開第一段星際穿越特效
        3. 穿越中段：居中隔行英文「Rise and Shine, / Detective of Memes」帶陰影浮現，隨後以像素裂開風格爆散消逝
        4. 正面雙眸：正對使用者的銀白眼眸於畫面中央浮現並緩緩睜開，右眼藏有底層真實神經網絡頁
        5. 推鏡抵達：鏡頭滑進右眼瞳孔＋最終星際穿越特效，無縫抵達主頁神經網絡球
     ===================================================================== */
  function buildAwakeningOverlay() {
    const el = document.createElement('div');
    el.id = 'awakening-stage';
    el.innerHTML = `
      <canvas id="awakening-portal-canvas"></canvas>
      <div class="dsh-bg-banner" aria-hidden="true">MEMEDETECTIVE // ARCHIVE 019</div>
      <div class="dsh-grid" aria-hidden="true"></div>
      <div class="welcome-typewriter" id="welcome-typewriter" aria-live="polite">
        <span class="wt-line wt-line-1" id="wt-line-1">Rise and Shine,</span>
        <span class="wt-line wt-line-2" id="wt-line-2">Detective of Memes</span>
      </div>
      <div class="boot-hmenu" id="boot-hmenu" aria-label="啟動選單">
        <div class="boot-hmenu-tray" role="menu">
          <button type="button" class="boot-hmenu-btn primary" id="boot-preview-btn" role="menuitem">▶ 預覽啟動動畫</button>
          <button type="button" class="boot-hmenu-btn" id="boot-enter-btn" role="menuitem">直接進入 ↗</button>
        </div>
        <button type="button" class="boot-hmenu-toggle" id="boot-hmenu-toggle" aria-expanded="false" aria-label="展開右上角選單" title="展開選單（預覽動畫／直接進入）">
          <span class="hmenu-arrow" aria-hidden="true">‹</span>
        </button>
      </div>
      <aside class="boot-console" aria-live="polite">
        <div class="boot-kicker" id="boot-kicker-text">MEMEDETECTIVE // SYSTEM INIT<span class="boot-cursor"></span></div>
        <h2 class="boot-title is-standby" id="boot-title-text">系統<span>尚未啟動</span></h2>
        <p class="boot-sub" id="boot-sub-text">正在檢查後端 Tavily API 金鑰與搜尋服務連線狀態。</p>
        <div class="boot-card">
          <div class="boot-log-line" data-step="1"><span>[01] WEBGL 3D RENDERER</span><span class="ok">READY</span></div>
          <div class="boot-log-line" data-step="2"><span>[02] NEURAL NETWORK GLOBE</span><span class="ok">READY</span></div>
          <div class="boot-log-line" data-step="3"><span>[03] SEARCH &amp; RANKING MODULES</span><span class="ok">STANDBY</span></div>
          <div class="boot-log-line" data-step="4"><span>[04] TAVILY_API_KEY</span><span id="boot-api-status" class="warn">CHECKING…</span></div>
          <div class="boot-log-line" data-step="5"><span>[05] SEARCH SERVICE UPLINK</span><span id="boot-eye-status" class="err">OFFLINE</span></div>
          <div class="boot-progress-wrap"><div class="boot-progress-bar" id="boot-progress-bar"></div></div>
        </div>
        <div class="boot-gate" id="boot-gate" hidden>
          <button type="button" class="boot-launch-btn" id="boot-launch-btn">
            <span class="boot-launch-icon" aria-hidden="true">▶</span>
            <span class="boot-launch-label">進入系統</span>
            <span class="boot-launch-tag">ENTER</span>
          </button>
          <span class="boot-launch-hint">點擊畫面任意處或按 Enter / Space 啟動</span>
        </div>
      </aside>
    `;
    document.body.appendChild(el);
    return el;
  }

  function clamp01(v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
  function smoothstep(e0, e1, x) {
    const t = clamp01((x - e0) / Math.max(1e-5, e1 - e0));
    return t * t * (3 - 2 * t);
  }
  function easeInOutCubic(t) {
    const x = clamp01(t);
    return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
  }
  function easeOutCubic(t) {
    const x = 1 - clamp01(t);
    return 1 - x * x * x;
  }
  function easeOutQuart(t) {
    const x = 1 - clamp01(t);
    return 1 - x * x * x * x;
  }

  /** DSH 風格字元編碼亂碼切換動畫（將舊標題逐字亂碼跳動收斂為新標題並保留 span 漸層高亮） */
  function cipherMorphTitle(el, plainTarget, spanTarget, durationMs = 640) {
    if (!el) return () => {};
    const fromStr = (el.textContent || '').trim();
    const toStr = plainTarget + spanTarget;
    const splitAt = plainTarget.length;
    el.innerHTML = '';
    const plainNode = document.createTextNode(fromStr.slice(0, Math.min(splitAt, fromStr.length)));
    const spanEl = document.createElement('span');
    spanEl.textContent = fromStr.slice(Math.min(splitAt, fromStr.length));
    el.appendChild(plainNode);
    el.appendChild(spanEl);
    el.classList.add('is-morphing');

    const start = performance.now();
    let cancelled = false;
    let morphRaf = null;
    function tick(now) {
      if (cancelled) return;
      const p = clamp01((now - start) / durationMs);
      const step = Math.floor(now / 36);
      let buf = '';
      if (p < 0.24) {
        // 第一段：舊字元迅速編碼擾動成亂碼字元
        const scrambleCount = Math.ceil((p / 0.24) * fromStr.length);
        for (let i = 0; i < fromStr.length; i++) {
          buf += i < scrambleCount
            ? CIPHER_GLYPHS[(i * 5 + step) % CIPHER_GLYPHS.length]
            : fromStr[i];
        }
      } else {
        // 第二段：由左至右逐字解碼定格為新標題（同時切換為連線高光色）
        if (el.classList.contains('is-standby')) {
          el.classList.remove('is-standby');
          el.classList.add('is-online');
        }
        const q = (p - 0.24) / 0.76;
        const locked = Math.floor(q * toStr.length);
        for (let i = 0; i < toStr.length; i++) {
          buf += i < locked
            ? toStr[i]
            : CIPHER_GLYPHS[(i * 7 + step) % CIPHER_GLYPHS.length];
        }
      }
      plainNode.nodeValue = buf.slice(0, splitAt);
      spanEl.textContent = buf.slice(splitAt);
      if (p < 1) {
        morphRaf = requestAnimationFrame(tick);
      } else {
        plainNode.nodeValue = plainTarget;
        spanEl.textContent = spanTarget;
        el.classList.remove('is-morphing', 'is-standby');
        el.classList.add('is-online');
      }
    }
    morphRaf = requestAnimationFrame(tick);
    return () => {
      cancelled = true;
      if (morphRaf != null) cancelAnimationFrame(morphRaf);
      el.classList.remove('is-morphing');
    };
  }

  function drawCroppedImage(ctx, img, dx, dy, dw, dh, viewW, viewH) {
    if (!img || !img.complete || !img.naturalWidth || dw <= 0 || dh <= 0) return;
    const vx0 = Math.max(0, dx);
    const vy0 = Math.max(0, dy);
    const vx1 = Math.min(viewW, dx + dw);
    const vy1 = Math.min(viewH, dy + dh);
    if (vx1 <= vx0 || vy1 <= vy0) return;
    const iw = img.naturalWidth, ih = img.naturalHeight;
    const sx = ((vx0 - dx) / dw) * iw;
    const sy = ((vy0 - dy) / dh) * ih;
    const sw = ((vx1 - vx0) / dw) * iw;
    const sh = ((vy1 - vy0) / dh) * ih;
    ctx.drawImage(img, sx, sy, sw, sh, vx0, vy0, vx1 - vx0, vy1 - vy0);
  }

  function createAwakeningController(hooks = {}) {
    const getInlineCosmos = typeof hooks.getInlineCosmos === 'function' ? hooks.getInlineCosmos : () => null;
    // 高精細金屬銀睫星瞳透明背景正面雙眸 PNG（1351x291，右眼虹膜本體已精準挖空、上銀睫完整覆蓋）右側虹膜座標
    const EYES_ASPECT = 1351 / 291;
    const EYE_U = 0.7745;
    const EYE_V = 0.5620;
    const EYE_RX = 0.0785;
    const EYE_RY = 0.3320;
    const WELCOME_LINE_1 = 'Rise and Shine,';
    const WELCOME_LINE_2 = 'Detective of Memes';
    // 啟動演出配音（前半句「領域展開」0.00–1.35s → 靜音緩衝 1.35–1.96s → 後半句「無量空処」1.97–3.15s，總長 3.25s）
    const AWAKENING_AUDIO_URL = '/audio/awakening-domain.mp3?v=1';
    const AUDIO_START_T = 7.25;
    const AUDIO_DURATION = 3.25;

    // 預載透明背景金屬銀睫閉眼／挖空右眼睜眼高清 PNG（附版本參數避免瀏覽器快取舊圖）
    const imgClosed = new Image();
    imgClosed.src = '/img/eyes-front-closed.png?v=5';
    const imgOpen = new Image();
    imgOpen.src = '/img/eyes-front-open.png?v=5';

    // 啟動配音引擎（優先 Web Audio API 確保毫秒級音畫同步，並內建 HTMLAudioElement 降級備援與 Chrome/Safari 手勢解鎖）
    let audioCtx = null;
    let audioRawBytes = null;
    let audioBuffer = null;
    let audioFetchStarted = false;
    let audioFetchFailed = false;
    let audioDecodePromise = null;
    let activeAudioSource = null;
    let fallbackAudioEl = null;
    let audioPlayedThisRun = false;

    function ensureAudioContext() {
      if (audioCtx) return audioCtx;
      const Ctx = window.AudioContext || window.webkitAudioContext;
      if (!Ctx) return null;
      try {
        audioCtx = new Ctx();
      } catch (_) {
        audioCtx = null;
      }
      return audioCtx;
    }

    function decodeLoadedAudio() {
      if (audioBuffer || !audioRawBytes || audioDecodePromise) return audioDecodePromise;
      const ctx = ensureAudioContext();
      if (!ctx) return null;
      const copy = audioRawBytes.slice(0);
      audioDecodePromise = new Promise((resolve, reject) => {
        let settled = false;
        const ok = (buf) => { if (!settled) { settled = true; resolve(buf); } };
        const fail = (err) => { if (!settled) { settled = true; reject(err); } };
        try {
          const maybe = ctx.decodeAudioData(copy, ok, fail);
          if (maybe && typeof maybe.then === 'function') maybe.then(ok, fail);
        } catch (err) {
          fail(err);
        }
      }).then((decoded) => {
        audioBuffer = decoded;
        return decoded;
      }).catch(() => {
        audioDecodePromise = null;
        audioFetchFailed = true;
        return null;
      });
      return audioDecodePromise;
    }

    function preloadAwakeningAudio() {
      if (audioFetchStarted) {
        decodeLoadedAudio();
        return;
      }
      audioFetchStarted = true;
      if (!fallbackAudioEl && typeof Audio === 'function') {
        try {
          fallbackAudioEl = new Audio(AWAKENING_AUDIO_URL);
          fallbackAudioEl.preload = 'auto';
          fallbackAudioEl.volume = 0.92;
        } catch (_) {
          fallbackAudioEl = null;
        }
      }
      if (typeof fetch === 'function') {
        fetch(AWAKENING_AUDIO_URL)
          .then(r => (r.ok ? r.arrayBuffer() : null))
          .then(buf => {
            if (!buf) { audioFetchFailed = true; return; }
            audioRawBytes = buf;
            decodeLoadedAudio();
          })
          .catch(() => { audioFetchFailed = true; });
      } else {
        audioFetchFailed = true;
      }
    }

    function stopAwakeningAudio() {
      if (activeAudioSource) {
        try { activeAudioSource.stop(); } catch (_) {}
        try { activeAudioSource.disconnect(); } catch (_) {}
        activeAudioSource = null;
      }
      if (fallbackAudioEl) {
        try {
          fallbackAudioEl.pause();
          fallbackAudioEl.currentTime = 0;
        } catch (_) {}
      }
      audioPlayedThisRun = false;
    }

    function startAudioAtOffset(offsetSec) {
      if (audioPlayedThisRun) return true;
      const safeOffset = Math.max(0, offsetSec);
      if (safeOffset >= AUDIO_DURATION - 0.12) {
        audioPlayedThisRun = true;
        return true;
      }
      const ctx = ensureAudioContext();
      if (ctx && ctx.state === 'running' && audioBuffer) {
        try {
          const src = ctx.createBufferSource();
          src.buffer = audioBuffer;
          const gain = ctx.createGain();
          gain.gain.value = 0.92;
          src.connect(gain);
          gain.connect(ctx.destination);
          src.onended = () => {
            if (activeAudioSource === src) activeAudioSource = null;
          };
          src.start(0, safeOffset);
          activeAudioSource = src;
          audioPlayedThisRun = true;
          return true;
        } catch (_) {}
      }
      if (fallbackAudioEl && (!ctx || audioFetchFailed)) {
        try {
          fallbackAudioEl.muted = false;
          fallbackAudioEl.volume = 0.92;
          if (safeOffset > 0.04) fallbackAudioEl.currentTime = safeOffset;
          const p = fallbackAudioEl.play();
          if (p && typeof p.then === 'function') {
            audioPlayedThisRun = true;
            p.catch(() => { audioPlayedThisRun = false; });
            return true;
          }
          audioPlayedThisRun = true;
          return true;
        } catch (_) {}
      }
      return false;
    }

    function unlockAwakeningAudio(fromGesture) {
      preloadAwakeningAudio();
      const ctx = ensureAudioContext();
      if (ctx) {
        if (ctx.state === 'suspended') {
          const p = ctx.resume();
          if (p && typeof p.then === 'function') {
            p.then(() => {
              decodeLoadedAudio();
              if (ctx.state === 'running' && runningSequence && !audioPlayedThisRun) {
                const curT = (performance.now() - seqStart) / 1000;
                if (curT >= AUDIO_START_T) {
                  if (!startAudioAtOffset(curT - AUDIO_START_T) && audioDecodePromise) {
                    audioDecodePromise.then(() => {
                      if (runningSequence && !audioPlayedThisRun) {
                        startAudioAtOffset((performance.now() - seqStart) / 1000 - AUDIO_START_T);
                      }
                    });
                  }
                }
              }
            }).catch(() => {});
          }
        } else if (ctx.state === 'running') {
          decodeLoadedAudio();
          if (runningSequence && !audioPlayedThisRun) {
            const curT = (performance.now() - seqStart) / 1000;
            if (curT >= AUDIO_START_T) startAudioAtOffset(curT - AUDIO_START_T);
          }
        }
      }
      // 同步為 HTMLAudioElement 備援做靜音解鎖（相容未支援 Web Audio 的環境）
      if (fromGesture && fallbackAudioEl && !audioPlayedThisRun && (!ctx || audioFetchFailed)) {
        try {
          fallbackAudioEl.muted = true;
          const p = fallbackAudioEl.play();
          if (p && typeof p.then === 'function') {
            p.then(() => {
              if (!audioPlayedThisRun) {
                fallbackAudioEl.pause();
                fallbackAudioEl.currentTime = 0;
              }
              fallbackAudioEl.muted = false;
            }).catch(() => { fallbackAudioEl.muted = false; });
          }
        } catch (_) {}
      }
    }

    let stage = null;
    let canvas = null;
    let ctx = null;
    let rafId = null;
    let cancelTitleMorph = null;
    let timers = [];
    let pollId = null;
    let awaitingGate = false;
    let pendingGateBadge = 'ONLINE ✓';
    let runningSequence = false;
    let seqStart = 0;
    let lastNow = 0;
    let W = window.innerWidth;
    let H = window.innerHeight;
    let dpr = Math.min(window.devicePixelRatio || 1, 1.5);
    let parallaxX = 0, parallaxY = 0;
    let targetPx = 0, targetPy = 0;

    // 底層真實神經網絡頁中心座標（用於鎖定放進右眼瞳孔並無縫還原 1:1）
    let hubEl = null;
    let globeEl = null;
    let globeCx = W * 0.5;
    let globeCy = H * 0.5;
    let finalRotY = 0;
    let revealedChrome = false;
    let welcomePhase = 0; // 0=hidden, 1=emerging/visible, 2=pixel-shattering, 3=done
    let pixelShards = [];
    let shatterCrackLines = [];
    let shatterStartT = 0;

    // 待機深空微星與星際穿越光速星軌粒子
    const idleStars = [];
    const warpStars = [];
    const WARP_COLORS = ['#e0f9ff', '#5ce1e6', '#60a5fa', '#c084fc', '#fde68a', '#ffffff'];

    function initParticles() {
      idleStars.length = 0;
      for (let i = 0; i < 130; i++) {
        idleStars.push({
          x: Math.random(),
          y: Math.random(),
          r: 0.45 + Math.random() * 1.35,
          ph: Math.random() * Math.PI * 2,
          sp: 0.6 + Math.random() * 1.4
        });
      }
      warpStars.length = 0;
      for (let i = 0; i < 280; i++) {
        const ang = Math.random() * Math.PI * 2;
        const rad = 0.06 + Math.pow(Math.random(), 0.72) * 1.15;
        const z = Math.random() * 1.45 + 0.06;
        warpStars.push({
          x: Math.cos(ang) * rad,
          y: Math.sin(ang) * rad,
          z,
          prevZ: z,
          color: WARP_COLORS[i % WARP_COLORS.length],
          width: 0.9 + Math.random() * 1.5
        });
      }
    }
    initParticles();

    function clearTimers() {
      timers.forEach(t => clearTimeout(t));
      timers = [];
      if (pollId) { clearInterval(pollId); pollId = null; }
      if (cancelTitleMorph) { cancelTitleMorph(); cancelTitleMorph = null; }
    }

    function measureHubGeometry() {
      hubEl = document.querySelector('.hub-only-main');
      globeEl = document.getElementById('orbital-globe-inline');
      if (hubEl && globeEl) {
        const prevT = hubEl.style.transform;
        hubEl.style.transform = '';
        const hr = hubEl.getBoundingClientRect();
        const gr = globeEl.getBoundingClientRect();
        globeCx = gr.left + gr.width * 0.5;
        globeCy = gr.top + gr.height * 0.5;
        hubEl.style.transformOrigin = `${(globeCx - hr.left).toFixed(2)}px ${(globeCy - hr.top).toFixed(2)}px`;
        hubEl.style.transform = prevT;
      } else {
        globeCx = W * 0.5;
        globeCy = H * 0.5;
      }
    }

    function computeBaseEyesRect() {
      // 閉眼即採寬幅特寫並完整保留左右銀白眼尾羽翼，右眼挖空虹膜仍達 ~240px 清晰倒映窗口
      const bw = Math.min(W * 0.90, H * 2.38);
      const bh = bw / EYES_ASPECT;
      return { w: bw, h: bh, x: (W - bw) * 0.5, y: (H - bh) * 0.5 };
    }

    function resize() {
      if (!canvas) return;
      W = Math.max(1, window.innerWidth);
      H = Math.max(1, window.innerHeight);
      dpr = Math.min(window.devicePixelRatio || 1, 1.5);
      canvas.width = Math.floor(W * dpr);
      canvas.height = Math.floor(H * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      measureHubGeometry();
    }

    function resetHubTransform() {
      if (hubEl) {
        hubEl.style.transform = '';
        hubEl.style.transformOrigin = '';
      }
      document.body.classList.remove('portal-intro-active', 'portal-intro-reveal');
    }

    function resetWelcomeBanner() {
      welcomePhase = 0;
      pixelShards = [];
      shatterCrackLines = [];
      shatterStartT = 0;
      const box = document.getElementById('welcome-typewriter');
      if (box) box.classList.remove('is-visible', 'is-shattered');
    }

    /**
     * 精準擷取畫面上兩行英文歡迎詞的實際座標與字體，離屏光柵化後切成銳利像素塊＋斷裂板塊，
     * 呈現「先沿像素裂縫綻裂閃光、隨即像素碎片爆散消逝於深空」的立體像素裂開特效（Chrome/Safari 皆 60fps）。
     */
    function buildWelcomePixelShards() {
      pixelShards = [];
      shatterCrackLines = [];
      const line1El = document.getElementById('wt-line-1');
      const line2El = document.getElementById('wt-line-2');
      if (!line1El || !line2El) return;

      const r1 = line1El.getBoundingClientRect();
      const r2 = line2El.getBoundingClientRect();
      if (r1.width < 4 || r1.height < 4 || r2.width < 4 || r2.height < 4) return;
      const minX = Math.max(0, Math.floor(Math.min(r1.left, r2.left) - 28));
      const minY = Math.max(0, Math.floor(Math.min(r1.top, r2.top) - 24));
      const maxX = Math.min(W, Math.ceil(Math.max(r1.right, r2.right) + 28));
      const maxY = Math.min(H, Math.ceil(Math.max(r1.bottom, r2.bottom) + 24));
      const bw = Math.max(40, maxX - minX);
      const bh = Math.max(30, maxY - minY);

      const off = document.createElement('canvas');
      off.width = bw;
      off.height = bh;
      const octx = off.getContext('2d', { willReadFrequently: true });
      if (!octx) return;

      octx.textAlign = 'center';
      octx.textBaseline = 'middle';

      const drawStyledLine = (el, text, rect, fillHex) => {
        const cs = window.getComputedStyle(el);
        const fontSize = parseFloat(cs.fontSize) || 44;
        const fontWeight = cs.fontWeight || '800';
        const fontFamily = cs.fontFamily || '"Orbitron","Segoe UI",sans-serif';
        octx.font = `${fontWeight} ${fontSize.toFixed(1)}px ${fontFamily}`;
        const cx = rect.left + rect.width * 0.5 - minX;
        const cy = rect.top + rect.height * 0.5 - minY;
        const ls = parseFloat(cs.letterSpacing) || 0;

        octx.save();
        octx.shadowColor = 'rgba(0, 4, 18, 0.85)';
        octx.shadowBlur = 10;
        octx.shadowOffsetY = 5;
        octx.fillStyle = fillHex;
        if (Math.abs(ls) > 0.5) {
          const chars = Array.from(text);
          const widths = chars.map(ch => octx.measureText(ch).width);
          const totalW = widths.reduce((a, b) => a + b, 0) + ls * Math.max(0, chars.length - 1);
          let curX = cx - totalW * 0.5;
          octx.textAlign = 'left';
          for (let i = 0; i < chars.length; i++) {
            octx.fillText(chars[i], curX, cy);
            curX += widths[i] + ls;
          }
        } else {
          octx.fillText(text, cx, cy);
        }
        octx.restore();
      };

      drawStyledLine(line1El, WELCOME_LINE_1, r1, '#edf7ff');
      drawStyledLine(line2El, WELCOME_LINE_2, r2, '#c8f6ff');

      let imgData;
      try {
        imgData = octx.getImageData(0, 0, bw, bh).data;
      } catch (_) {
        return;
      }

      // 依視窗面積自動計算像素格大小，確保視覺銳利且像素總數維持在 60fps 甜點區（~1200–2200 塊）
      const targetStep = Math.max(3, Math.min(7, Math.round(Math.sqrt((bw * bh) / 48000))));
      const centers = [
        { x: minX + bw * 0.24, y: minY + bh * 0.34, dx: -1.1, dy: -0.55 },
        { x: minX + bw * 0.50, y: minY + bh * 0.56, dx: 0.15, dy: 0.85 },
        { x: minX + bw * 0.77, y: minY + bh * 0.42, dx: 1.15, dy: -0.45 },
        { x: minX + bw * 0.38, y: minY + bh * 0.72, dx: -0.65, dy: 0.95 },
        { x: minX + bw * 0.64, y: minY + bh * 0.24, dx: 0.70, dy: -0.85 }
      ];

      // 產生 3 條折線閃光裂縫供裂開瞬間繪製
      for (let c = 0; c < 3; c++) {
        const pts = [];
        let px = minX + bw * (0.18 + c * 0.30);
        let py = minY + bh * (c % 2 === 0 ? 0.08 : 0.92);
        const dirY = c % 2 === 0 ? 1 : -1;
        pts.push({ x: px, y: py });
        for (let s = 1; s <= 6; s++) {
          px += (Math.random() - 0.46) * (bw * 0.11);
          py += dirY * (bh * 0.15);
          pts.push({ x: px, y: py });
        }
        shatterCrackLines.push(pts);
      }

      const textCx = minX + bw * 0.5;
      const textCy = minY + bh * 0.5;
      const maxShards = 2400;
      const rawPoints = [];

      for (let y = 0; y < bh; y += targetStep) {
        for (let x = 0; x < bw; x += targetStep) {
          const idx = (y * bw + x) * 4;
          const a = imgData[idx + 3];
          if (a < 58) continue;
          rawPoints.push({
            x: minX + x,
            y: minY + y,
            r: imgData[idx],
            g: imgData[idx + 1],
            b: imgData[idx + 2],
            a: a / 255
          });
        }
      }

      const stride = rawPoints.length > maxShards ? Math.ceil(rawPoints.length / maxShards) : 1;
      for (let i = 0; i < rawPoints.length; i += stride) {
        const pt = rawPoints[i];
        // 尋找最近與次近板塊中心，計算與板塊斷裂邊界的距離（越靠近裂縫越早爆裂發亮！）
        let bestIdx = 0, bestD = Infinity, secondD = Infinity;
        for (let c = 0; c < centers.length; c++) {
          const d = Math.hypot(pt.x - centers[c].x, pt.y - centers[c].y);
          if (d < bestD) {
            secondD = bestD;
            bestD = d;
            bestIdx = c;
          } else if (d < secondD) {
            secondD = d;
          }
        }
        const seamDist = secondD - bestD;
        const onSeam = seamDist < targetStep * 3.4;
        const plate = centers[bestIdx];
        const rx = pt.x - textCx;
        const ry = pt.y - textCy;
        const rDist = Math.hypot(rx, ry) || 1;
        const burstSpeed = (65 + Math.random() * 175) * (onSeam ? 1.22 : 0.90);

        pixelShards.push({
          x0: pt.x,
          y0: pt.y,
          size: targetStep + (stride > 1 ? 1 : 0),
          plateDx: plate.dx * (12 + Math.random() * 14),
          plateDy: plate.dy * (12 + Math.random() * 14),
          vx: (rx / rDist) * burstSpeed * 0.68 + plate.dx * (45 + Math.random() * 82) + (Math.random() - 0.5) * 78,
          vy: (ry / rDist) * burstSpeed * 0.62 + plate.dy * (38 + Math.random() * 72) + (Math.random() - 0.5) * 68,
          delay: onSeam
            ? (0.16 + Math.random() * 0.24)
            : (0.34 + Math.min(0.46, seamDist / Math.max(80, bw * 0.42)) + Math.random() * 0.22),
          onSeam,
          r: pt.r,
          g: pt.g,
          b: pt.b,
          a: pt.a,
          chroma: Math.random() > 0.52 ? 1 : -1
        });
      }
    }

    function drawWelcomePixelShards(elapsed) {
      if (!pixelShards.length) return;
      ctx.save();
      // 階段 A（0.00s -> 0.64s）：裂縫電弧閃光從容撕開文字斷面，清楚呈現像素裂開的過程
      if (elapsed < 0.64 && shatterCrackLines.length) {
        const crackAlpha = Math.sin(clamp01(elapsed / 0.64) * Math.PI) * 0.95;
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        ctx.lineCap = 'square';
        ctx.lineJoin = 'miter';
        for (const pts of shatterCrackLines) {
          ctx.strokeStyle = `rgba(165, 243, 252, ${crackAlpha.toFixed(3)})`;
          ctx.lineWidth = 2.6;
          ctx.beginPath();
          ctx.moveTo(pts[0].x, pts[0].y);
          for (let i = 1; i < pts.length; i++) ctx.lineTo(pts[i].x, pts[i].y);
          ctx.stroke();

          ctx.strokeStyle = `rgba(255, 255, 255, ${(crackAlpha * 0.88).toFixed(3)})`;
          ctx.lineWidth = 1.1;
          ctx.stroke();
        }
        ctx.restore();
      }

      // 階段 B（0.00s -> 2.45s）：像素板塊先緩緩沿裂縫錯位拉開，再由裂口向外逐層崩解飄散
      const splitEase = easeOutCubic(elapsed / 0.56);
      for (let i = 0; i < pixelShards.length; i++) {
        const s = pixelShards[i];
        const moveT = Math.max(0, elapsed - s.delay);
        const lifeP = clamp01(moveT / 1.62);
        if (lifeP >= 1) continue;

        const drift = moveT * moveT * 0.42 + moveT * 0.44;
        const px = s.x0 + s.plateDx * splitEase + s.vx * drift;
        const py = s.y0 + s.plateDy * splitEase + s.vy * drift + moveT * moveT * 22;
        const sz = Math.max(1.2, s.size * (1 - lifeP * 0.42));
        const alpha = s.a * (1 - Math.pow(lifeP, 1.65));
        if (alpha <= 0.02) continue;

        // 像素裂開瞬間與飄散過程的青紫像素色差殘影
        if (moveT > 0.02 && lifeP < 0.78) {
          const ghostOff = (1.8 + lifeP * 8.5) * s.chroma;
          ctx.fillStyle = s.chroma > 0
            ? `rgba(92, 225, 230, ${(alpha * 0.46).toFixed(3)})`
            : `rgba(192, 132, 252, ${(alpha * 0.42).toFixed(3)})`;
          ctx.fillRect(Math.round(px + ghostOff), Math.round(py), sz, sz);
        }

        // 裂縫邊緣像素拉長高亮成熾白青光，強化像素撕裂感
        const flash = s.onSeam && elapsed < 0.58 ? (1 - elapsed / 0.58) : 0;
        const cr = Math.min(255, Math.round(s.r + (255 - s.r) * flash));
        const cg = Math.min(255, Math.round(s.g + (250 - s.g) * flash));
        const cb = Math.min(255, Math.round(s.b + (255 - s.b) * flash));

        ctx.fillStyle = `rgba(${cr}, ${cg}, ${cb}, ${alpha.toFixed(3)})`;
        ctx.fillRect(Math.round(px), Math.round(py), sz, sz);
      }
      ctx.restore();
    }

    function stopLoop() {
      if (rafId != null) {
        cancelAnimationFrame(rafId);
        rafId = null;
      }
    }

    function hideReadyGate() {
      awaitingGate = false;
      const gate = document.getElementById('boot-gate');
      if (gate) {
        gate.classList.remove('is-visible');
        gate.hidden = true;
      }
      if (stage) stage.classList.remove('is-awaiting-enter');
    }

    function close() {
      clearTimers();
      stopLoop();
      stopAwakeningAudio();
      hideReadyGate();
      runningSequence = false;
      revealedChrome = false;
      resetWelcomeBanner();
      resetHubTransform();
      if (stage) {
        stage.classList.remove('active', 'phase-running');
      }
      try { sessionStorage.setItem('md_awakened', '1'); } catch (_) {}
    }

    function renderFrame(now) {
      if (!stage || !stage.classList.contains('active')) {
        rafId = null;
        return;
      }
      const dt = Math.min(0.05, (now - lastNow) / 1000);
      lastNow = now;
      const tSec = now * 0.001;

      parallaxX += (targetPx - parallaxX) * Math.min(1, dt * 6.5);
      parallaxY += (targetPy - parallaxY) * Math.min(1, dt * 6.5);

      const base = computeBaseEyesRect();
      const baseEyeX = base.x + base.w * EYE_U;
      const baseEyeY = base.y + base.h * EYE_V;

      let eyesPresence = 0; // 待機與第一段穿越時完全不顯示人物，直到打字機消散後才在中央浮現正面雙眸
      let openMix = 0;
      let portalOpen = 0;
      let portalBoost = 1;
      let eyesZoom = 1;
      let centerP = 0;
      let veilAlpha = 1;
      let warpIntensity = 0;
      let anamorphicFlash = 0;
      let irisGlowAlpha = 0;
      let pxScale = 1;

      if (runningSequence) {
        const t = (now - seqStart) / 1000;
        pxScale = Math.max(0, 1 - smoothstep(1.10, 1.85, t));

        // 階段 1（0.00s -> 1.72s）：左側「系統尚未啟動」從容編碼解碼為「已成功連上系統」並停頓辨識
        // 階段 2（1.68s -> 7.50s）：第一段星際穿越特效（配合延長的歡迎詞與像素裂開節奏）
        const warp1In = smoothstep(1.68, 2.32, t);
        const warp1Out = 1.0 - smoothstep(6.65, 7.50, t);
        const warp1 = warp1In * warp1Out;

        // 階段 3（2.15s -> 7.95s）：兩行英文「Rise and Shine, / Detective of Memes」從容浮現停留 3.3s，再以 2.5s 像素裂開漸散
        const wtBox = document.getElementById('welcome-typewriter');
        if (wtBox) {
          if (t >= 2.15 && t < 5.45) {
            if (welcomePhase === 0) {
              welcomePhase = 1;
              wtBox.classList.remove('is-shattered');
              wtBox.classList.add('is-visible');
            }
          } else if (t >= 5.45 && t < 7.95) {
            if (welcomePhase < 2) {
              welcomePhase = 2;
              shatterStartT = t;
              buildWelcomePixelShards();
              if (pixelShards.length) wtBox.classList.add('is-shattered');
              else wtBox.classList.remove('is-visible');
            }
          } else if (t >= 7.95 && welcomePhase < 3) {
            welcomePhase = 3;
            wtBox.classList.remove('is-visible', 'is-shattered');
            pixelShards = [];
            shatterCrackLines = [];
          }
        }

        // 階段 4（7.10s -> 10.20s）：文字散盡後閉眼銀眸現身並同步響起前半句「領域展開」(7.25s–8.60s)，
        // 經過中間靜音緩衝 (8.60s–9.21s) 蓄力，於 8.95s 緩緩睜開雙眸露出右眼內 3D 神經星球並精準銜接後半句「無量空処」(9.22s–10.40s)
        if (!audioPlayedThisRun && t >= AUDIO_START_T) {
          startAudioAtOffset(t - AUDIO_START_T);
        }
        eyesPresence = smoothstep(7.10, 7.90, t);
        const openP = smoothstep(8.95, 10.20, t);
        openMix = openP;
        portalOpen = smoothstep(9.08, 10.15, t);
        anamorphicFlash = Math.sin(openP * Math.PI);

        // 階段 5（10.10s -> 12.90s）：完整凝視巨大右眼內的神經網絡球與四張子分頁，隨後緩慢加速穿入瞳孔
        const gentlePush = smoothstep(10.10, 11.20, t) * 0.14;
        const diveP = easeInOutCubic((t - 11.20) / 1.70);
        eyesZoom = 1.0 + gentlePush + diveP * 5.8;
        centerP = easeInOutCubic((t - 10.80) / 1.70);
        portalBoost = 1.0 + Math.pow(clamp01((t - 12.00) / 0.90), 2.0) * 5.6;
        veilAlpha = 1.0 - smoothstep(12.15, 12.90, t);
        irisGlowAlpha = portalOpen * (1.0 - smoothstep(11.90, 12.70, t));

        // 階段 6（12.40s -> 14.80s）：最終星際穿越特效，從容滑入主頁神經網絡球
        const warp2In = smoothstep(12.40, 13.00, t);
        const warp2Out = 1.0 - smoothstep(13.70, 14.80, t);
        const warp2 = warp2In * warp2Out;
        warpIntensity = Math.max(warp1, warp2);

        // 同步操控底層真實神經網絡頁：放大至 0.255 鎖進巨大右眼，直接透過眼睛即可清楚看到裡面的四張子分頁！
        const camX = baseEyeX + (globeCx - baseEyeX) * centerP;
        const camY = baseEyeY + (globeCy - baseEyeY) * centerP;

        let hubScale;
        if (t < 11.20) {
          hubScale = 0.255 + smoothstep(10.10, 11.20, t) * 0.055;
        } else if (t < 12.87) {
          hubScale = 0.310 + diveP * 0.360;
        } else {
          hubScale = 0.670 + easeOutCubic((t - 12.87) / 1.83) * 0.330;
        }
        if (hubEl) {
          const tx = camX - globeCx;
          const ty = camY - globeCy;
          hubEl.style.transform = `translate3d(${tx.toFixed(2)}px, ${ty.toFixed(2)}px, 0) scale(${hubScale.toFixed(4)})`;
        }

        // 讓神經網絡球＋360° 全景星海緩緩轉動進場，於主頁優雅定格
        const cosmos = getInlineCosmos();
        if (cosmos) {
          const rotP = easeOutQuart((t - 9.15) / 5.55);
          cosmos.rotY = finalRotY - (1.0 - rotP) * 1.35;
        }

        if (t >= 13.80 && !revealedChrome) {
          revealedChrome = true;
          document.body.classList.add('portal-intro-reveal');
        }
        if (t >= 14.95) {
          close();
          return;
        }
      }

      const camCenterX = baseEyeX + (globeCx - baseEyeX) * centerP;
      const camCenterY = baseEyeY + (globeCy - baseEyeY) * centerP;
      const drawW = base.w * eyesZoom;
      const drawH = base.h * eyesZoom;
      const drawX = camCenterX - drawW * EYE_U;
      const drawY = camCenterY - drawH * EYE_V;

      ctx.clearRect(0, 0, W, H);

      // 層 1：深空黑幕遮罩（閉眼與第一段穿越期間 100% 擋住底層頁面，待正面雙眸浮現並睜眼才開出右眼窗口）
      if (veilAlpha > 0.004) {
        ctx.save();
        ctx.globalCompositeOperation = 'source-over';
        ctx.globalAlpha = veilAlpha;

        ctx.fillStyle = '#030614';
        ctx.fillRect(0, 0, W, H);

        // 柔和深空星雲氛圍光
        const bgAura1 = ctx.createRadialGradient(W * 0.52, H * 0.50, 10, W * 0.52, H * 0.50, Math.max(W, H) * 0.62);
        bgAura1.addColorStop(0, 'rgba(32, 74, 152, 0.22)');
        bgAura1.addColorStop(1, 'rgba(3, 6, 20, 0)');
        ctx.fillStyle = bgAura1;
        ctx.fillRect(0, 0, W, H);

        const bgAura2 = ctx.createRadialGradient(W * 0.22, H * 0.56, 10, W * 0.22, H * 0.56, Math.max(W, H) * 0.52);
        bgAura2.addColorStop(0, 'rgba(92, 42, 166, 0.14)');
        bgAura2.addColorStop(1, 'rgba(3, 6, 20, 0)');
        ctx.fillStyle = bgAura2;
        ctx.fillRect(0, 0, W, H);

        // 深空微星始終在透明雙眸周圍與睫毛縫隙閃爍（因雙眸為透明 PNG，星空可完整透出）
        const starVis = 1 - warpIntensity * 0.55;
        for (let i = 0; i < idleStars.length; i++) {
          const s = idleStars[i];
          const tw = 0.45 + 0.55 * Math.sin(tSec * s.sp + s.ph);
          ctx.fillStyle = `rgba(210, 236, 255, ${(tw * 0.76 * starVis).toFixed(2)})`;
          ctx.beginPath();
          ctx.arc(s.x * W + parallaxX * 0.4 * pxScale, s.y * H + parallaxY * 0.4 * pxScale, s.r, 0, Math.PI * 2);
          ctx.fill();
        }

        // 先於深空黑幕遮罩上挖開右眼洞口（先挖黑幕 -> 再疊角膜倒映玻璃層 -> 最後覆蓋銀睫雙眸 PNG，讓上銀睫與下眼線 100% 精準遮罩在角膜之前！）
        if (portalOpen > 0.004 && eyesPresence > 0.2) {
          const rx = Math.max(1, drawW * EYE_RX * portalOpen * portalBoost);
          const ry = Math.max(1, drawH * EYE_RY * portalOpen * portalBoost);
          ctx.save();
          ctx.globalCompositeOperation = 'destination-out';
          ctx.globalAlpha = 1;
          ctx.translate(camCenterX, camCenterY);
          ctx.scale(rx, ry);
          const hole = ctx.createRadialGradient(0, 0, 0.0, 0, 0, 1.0);
          hole.addColorStop(0.0, 'rgba(0,0,0,1)');
          hole.addColorStop(0.84, 'rgba(0,0,0,1)');
          hole.addColorStop(0.96, 'rgba(0,0,0,0.72)');
          hole.addColorStop(1.0, 'rgba(0,0,0,0)');
          ctx.fillStyle = hole;
          ctx.beginPath();
          ctx.arc(0, 0, 1.0, 0, Math.PI * 2);
          ctx.fill();
          ctx.restore();

          // 右眼曲面角膜玻璃倒映層（繪製在挖空黑幕之後、銀睫雙眸 PNG 之前，絕不溢出蓋到上下銀色眼睫！）
          if (irisGlowAlpha > 0.004) {
            ctx.save();
            ctx.beginPath();
            ctx.ellipse(camCenterX, camCenterY, rx * 0.98, ry * 0.98, 0, 0, Math.PI * 2);
            ctx.clip();

            // 1. 球面角膜邊緣景深漸層（讓底層神經網絡球自然內嵌於水潤立體眼球中）
            ctx.globalCompositeOperation = 'source-over';
            ctx.globalAlpha = veilAlpha;
            ctx.save();
            ctx.translate(camCenterX, camCenterY);
            ctx.scale(rx, ry);
            const depthGrad = ctx.createRadialGradient(0, 0.06, 0.48, 0, 0, 1.0);
            depthGrad.addColorStop(0.0, 'rgba(6, 18, 42, 0)');
            depthGrad.addColorStop(0.70, `rgba(12, 34, 72, ${(irisGlowAlpha * 0.22).toFixed(3)})`);
            depthGrad.addColorStop(0.88, `rgba(8, 22, 54, ${(irisGlowAlpha * 0.48).toFixed(3)})`);
            depthGrad.addColorStop(1.0, `rgba(3, 8, 22, ${(irisGlowAlpha * 0.72).toFixed(3)})`);
            ctx.fillStyle = depthGrad;
            ctx.beginPath();
            ctx.arc(0, 0, 1.0, 0, Math.PI * 2);
            ctx.fill();
            ctx.restore();

            // 2. 上眼瞼投射至角膜上緣的真實弧形暗影
            const lidGrad = ctx.createLinearGradient(camCenterX, camCenterY - ry, camCenterX, camCenterY + ry * 0.10);
            lidGrad.addColorStop(0.0, `rgba(2, 6, 18, ${(irisGlowAlpha * 0.78).toFixed(3)})`);
            lidGrad.addColorStop(0.42, `rgba(5, 14, 34, ${(irisGlowAlpha * 0.30).toFixed(3)})`);
            lidGrad.addColorStop(0.76, 'rgba(5, 14, 34, 0)');
            ctx.fillStyle = lidGrad;
            ctx.fillRect(camCenterX - rx, camCenterY - ry, rx * 2, ry * 1.15);

            // 3. 水潤角膜反光：下緣冰青月牙微光 + 與左眼完全對稱呼應的銳利白色角膜高光點
            ctx.globalCompositeOperation = 'lighter';
            ctx.save();
            ctx.translate(camCenterX, camCenterY + ry * 0.16);
            ctx.scale(rx * 0.88, ry * 0.74);
            const lowerCrescent = ctx.createRadialGradient(0, 0.22, 0.48, 0, 0.16, 1.0);
            lowerCrescent.addColorStop(0, 'rgba(130, 232, 255, 0)');
            lowerCrescent.addColorStop(0.74, `rgba(130, 232, 255, ${(irisGlowAlpha * 0.24).toFixed(3)})`);
            lowerCrescent.addColorStop(0.92, `rgba(220, 248, 255, ${(irisGlowAlpha * 0.36).toFixed(3)})`);
            lowerCrescent.addColorStop(1.0, 'rgba(220, 248, 255, 0)');
            ctx.fillStyle = lowerCrescent;
            ctx.beginPath();
            ctx.arc(0, 0, 1.0, 0.10 * Math.PI, 0.90 * Math.PI);
            ctx.fill();
            ctx.restore();

            // 左上水潤彎月主高光（精準位於眼瞼下方，不觸及睫毛）
            ctx.save();
            ctx.translate(camCenterX - rx * 0.36, camCenterY - ry * 0.16);
            ctx.rotate(-0.42);
            ctx.fillStyle = `rgba(255, 255, 255, ${(irisGlowAlpha * 0.86).toFixed(3)})`;
            ctx.beginPath();
            ctx.ellipse(0, 0, Math.max(2.5, rx * 0.13), Math.max(1.5, ry * 0.062), 0, 0, Math.PI * 2);
            ctx.fill();
            ctx.restore();

            // 右上微星反光點
            ctx.fillStyle = `rgba(235, 250, 255, ${(irisGlowAlpha * 0.72).toFixed(3)})`;
            ctx.beginPath();
            ctx.arc(camCenterX + rx * 0.34, camCenterY - ry * 0.24, Math.max(1.8, rx * 0.044), 0, Math.PI * 2);
            ctx.fill();

            ctx.restore();
          }
        }

        // 正面銀睫雙眸特寫（覆蓋於黑幕洞口與角膜倒映之上！因右眼虹膜已挖空，上下銀睫與眼白 100% 銳利包覆眼內星球！）
        if (eyesPresence > 0.004) {
          ctx.globalCompositeOperation = 'source-over';
          if (openMix < 0.995) {
            ctx.globalAlpha = veilAlpha * eyesPresence * (1 - openMix * 0.92);
            drawCroppedImage(ctx, imgClosed, drawX, drawY, drawW, drawH, W, H);
          }
          if (openMix > 0.005) {
            ctx.globalAlpha = veilAlpha * eyesPresence * openMix;
            drawCroppedImage(ctx, imgOpen, drawX, drawY, drawW, drawH, W, H);
          }
        }
        ctx.restore();
      }

      // 層 2：睜眼瞬間橫跨銀眸的銀白冰青電影變形光束
      if (eyesPresence > 0.2 && anamorphicFlash > 0.01) {
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        const fw = drawW * 0.56 * (0.25 + anamorphicFlash * 0.75);
        const fh = Math.max(3, drawH * 0.010);
        const midY = drawY + drawH * EYE_V;
        const midX = drawX + drawW * 0.5;
        const fg = ctx.createLinearGradient(midX - fw, midY, midX + fw, midY);
        fg.addColorStop(0, 'rgba(148, 210, 248, 0)');
        fg.addColorStop(0.32, `rgba(148, 232, 255, ${(anamorphicFlash * 0.34).toFixed(3)})`);
        fg.addColorStop(0.5, `rgba(245, 252, 255, ${(anamorphicFlash * 0.86).toFixed(3)})`);
        fg.addColorStop(0.68, `rgba(203, 218, 236, ${(anamorphicFlash * 0.34).toFixed(3)})`);
        fg.addColorStop(1, 'rgba(203, 218, 236, 0)');
        ctx.fillStyle = fg;
        ctx.fillRect(midX - fw, midY - fh * 0.5, fw * 2, fh);
        ctx.restore();
      }

      // 層 3：星際穿越特效（第一段：打字機歡迎背景穿越；第二段：穿過右眼抵達主畫面）
      if (warpIntensity > 0.004) {
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        const wx = globeCx;
        const wy = globeCy;
        const maxR = Math.hypot(W, H) * 0.78;
        const scaleF = Math.min(W, H) * 0.56;

        const tun = ctx.createRadialGradient(wx, wy, 10, wx, wy, maxR * 0.72);
        tun.addColorStop(0, `rgba(165, 243, 252, ${(warpIntensity * 0.22).toFixed(3)})`);
        tun.addColorStop(0.34, `rgba(56, 189, 248, ${(warpIntensity * 0.14).toFixed(3)})`);
        tun.addColorStop(0.66, `rgba(139, 92, 246, ${(warpIntensity * 0.09).toFixed(3)})`);
        tun.addColorStop(1, 'rgba(4, 7, 20, 0)');
        ctx.fillStyle = tun;
        ctx.fillRect(0, 0, W, H);

        for (let rIdx = 0; rIdx < 6; rIdx++) {
          const ph = ((tSec * 1.45 + rIdx / 6) % 1);
          const rad = Math.pow(ph, 2.05) * maxR;
          const rAlpha = Math.sin(ph * Math.PI) * warpIntensity * 0.34;
          if (rAlpha < 0.008 || rad < 8) continue;
          ctx.strokeStyle = rIdx % 2 === 0
            ? `rgba(92, 225, 230, ${rAlpha.toFixed(3)})`
            : `rgba(192, 132, 252, ${(rAlpha * 0.85).toFixed(3)})`;
          ctx.lineWidth = 1.2 + ph * 2.6;
          ctx.beginPath();
          ctx.arc(wx, wy, rad, 0, Math.PI * 2);
          ctx.stroke();
        }

        const stepZ = dt * (0.35 + warpIntensity * 2.95);
        ctx.lineCap = 'round';
        for (let i = 0; i < warpStars.length; i++) {
          const s = warpStars[i];
          const trailZ = Math.min(1.52, s.z + stepZ * (1.2 + warpIntensity * 2.4));
          s.z -= stepZ;
          if (s.z <= 0.04) {
            const ang = Math.random() * Math.PI * 2;
            const rad = 0.07 + Math.pow(Math.random(), 0.72) * 1.15;
            s.x = Math.cos(ang) * rad;
            s.y = Math.sin(ang) * rad;
            s.z = 1.46;
            continue;
          }
          const x1 = wx + (s.x / trailZ) * scaleF;
          const y1 = wy + (s.y / trailZ) * scaleF;
          const x2 = wx + (s.x / s.z) * scaleF;
          const y2 = wy + (s.y / s.z) * scaleF;
          if ((x2 < -60 && x1 < -60) || (x2 > W + 60 && x1 > W + 60) || (y2 < -60 && y1 < -60) || (y2 > H + 60 && y1 > H + 60)) continue;
          const depth = clamp01((1.48 - s.z) / 1.44);
          ctx.globalAlpha = depth * warpIntensity * 0.92;
          ctx.strokeStyle = s.color;
          ctx.lineWidth = Math.max(0.8, s.width * (0.4 + depth * 1.45));
          ctx.beginPath();
          ctx.moveTo(x1, y1);
          ctx.lineTo(x2, y2);
          ctx.stroke();
        }
        ctx.restore();
      }

      // 層 3.5：英文歡迎詞像素裂開與碎片爆散（緊接在星際穿越光束上方渲染，讓裂開像素清晰銳利）
      if (runningSequence && welcomePhase === 2 && pixelShards.length) {
        const shatterElapsed = ((now - seqStart) / 1000) - shatterStartT;
        if (shatterElapsed >= 0 && shatterElapsed < 2.55) {
          drawWelcomePixelShards(shatterElapsed);
        }
      }

      rafId = requestAnimationFrame(renderFrame);
    }

    function startLoop() {
      stopLoop();
      lastNow = performance.now();
      rafId = requestAnimationFrame(renderFrame);
    }

    function enterReadyGate(labelText) {
      if (!stage || runningSequence) return;
      clearTimers();
      awaitingGate = true;
      pendingGateBadge = labelText || 'ONLINE ✓';

      const titleEl = document.getElementById('boot-title-text');
      const apiEl = document.getElementById('boot-api-status');
      const eyeEl = document.getElementById('boot-eye-status');
      const bar = document.getElementById('boot-progress-bar');
      const subText = document.getElementById('boot-sub-text');
      const gate = document.getElementById('boot-gate');

      // 與 runAwakenSequence 一致：只有真的連上 Tavily（ONLINE）才顯示「已連線」
      const live = String(pendingGateBadge).startsWith('ONLINE');
      const replay = !live && document.body.dataset.apiState === 'REPLAY';
      if (subText) subText.textContent = live
        ? '已偵測到 API 金鑰與 3D 搜尋核心，點擊即可啟動星際介面與語音演出。'
        : (replay ? '離線重播模式：顯示事先錄製的搜尋結果，並非即時 Tavily 搜尋。點擊即可進入。' : '動畫預覽：尚未連線 Tavily，不會執行即時搜尋。點擊即可進入。');
      if (titleEl) cancelTitleMorph = live
        ? cipherMorphTitle(titleEl, '已成功', '連上系統', 860)
        : (replay ? cipherMorphTitle(titleEl, '離線重播', '模式啟動', 860) : cipherMorphTitle(titleEl, '動畫', '預覽', 860));
      if (apiEl) { apiEl.textContent = live ? pendingGateBadge : (replay ? 'NOT USED（REPLAY）' : 'PREVIEW'); apiEl.className = live ? 'ok' : 'warn'; cipherReveal(apiEl, 480); }
      if (eyeEl) { eyeEl.textContent = live ? 'ONLINE ✓' : (replay ? 'OFFLINE · REPLAY' : 'OFFLINE · PREVIEW'); eyeEl.className = live ? 'ok' : 'warn'; cipherReveal(eyeEl, 560); }
      if (bar) bar.style.width = '100%';
      stage.querySelectorAll('.boot-log-line').forEach(l => l.classList.add('lit'));
      stage.classList.add('is-awaiting-enter');
      document.body.classList.add('portal-intro-active');
      document.body.classList.remove('portal-intro-reveal');

      if (gate) {
        gate.hidden = false;
        requestAnimationFrame(() => gate.classList.add('is-visible'));
      }
    }

    function launchFromGate() {
      if (!stage || !awaitingGate || runningSequence) return;
      const badge = pendingGateBadge;
      hideReadyGate();
      unlockAwakeningAudio(true);
      runAwakenSequence(badge, { skipConsoleMorph: true });
    }

    function runAwakenSequence(labelText, seqOpts = {}) {
      if (!stage || runningSequence) return;
      const skipConsoleMorph = !!seqOpts.skipConsoleMorph;
      hideReadyGate();
      runningSequence = true;
      revealedChrome = false;
      stopAwakeningAudio();
      unlockAwakeningAudio(false);
      resetWelcomeBanner();
      clearTimers();
      measureHubGeometry();

      const cosmos = getInlineCosmos();
      finalRotY = cosmos ? cosmos.rotY : 0;

      const titleEl = document.getElementById('boot-title-text');
      const apiEl = document.getElementById('boot-api-status');
      const eyeEl = document.getElementById('boot-eye-status');
      const bar = document.getElementById('boot-progress-bar');
      const subText = document.getElementById('boot-sub-text');
      const hmenu = document.getElementById('boot-hmenu');
      const hmenuToggle = document.getElementById('boot-hmenu-toggle');

      if (hmenu) hmenu.classList.remove('is-open');
      if (hmenuToggle) hmenuToggle.setAttribute('aria-expanded', 'false');
      if (document.activeElement && typeof document.activeElement.blur === 'function') {
        document.activeElement.blur();
      }
      if (!skipConsoleMorph) {
        // 只有真的連上 Tavily（ONLINE）才顯示「已連線」；離線重播與動畫預覽都不可冒充即時搜尋
        const live = String(labelText || 'ONLINE ✓').startsWith('ONLINE');
        const replay = !live && document.body.dataset.apiState === 'REPLAY';
        if (subText) subText.textContent = live
          ? '已偵測到 API 金鑰，正在載入搜尋服務與 3D 介面…'
          : (replay ? '離線重播模式：顯示事先錄製的搜尋結果，並非即時 Tavily 搜尋。' : '動畫預覽：尚未連線 Tavily，不會執行即時搜尋。');
        if (titleEl) cancelTitleMorph = live
          ? cipherMorphTitle(titleEl, '已成功', '連上系統', 1020)
          : (replay ? cipherMorphTitle(titleEl, '離線重播', '模式啟動', 1020) : cipherMorphTitle(titleEl, '動畫', '預覽', 1020));
        if (apiEl) { apiEl.textContent = live ? (labelText || 'ONLINE ✓') : (replay ? 'NOT USED（REPLAY）' : 'PREVIEW'); apiEl.className = live ? 'ok' : 'warn'; cipherReveal(apiEl, 520); }
        if (eyeEl) { eyeEl.textContent = live ? 'ONLINE ✓' : (replay ? 'OFFLINE · REPLAY' : 'OFFLINE · PREVIEW'); eyeEl.className = live ? 'ok' : 'warn'; cipherReveal(eyeEl, 620); }
        if (bar) bar.style.width = '100%';
        stage.querySelectorAll('.boot-log-line').forEach(l => l.classList.add('lit'));
      }

      // 在黑幕完全遮蔽的情況下隱藏外圍導覽列，並將真實神經網絡頁對齊備妥於右眼後方
      document.body.classList.add('portal-intro-active');
      document.body.classList.remove('portal-intro-reveal');

      if (skipConsoleMorph) {
        // 已在門檻頁完成「已成功連上系統」解碼：點擊瞬間立刻淡出面板並直接切入第一段星際穿越，零等待感且音畫相對節奏完全不變
        stage.classList.add('phase-running');
        seqStart = performance.now() - 1650;
      } else {
        // 待編碼變換從容完成「已成功連上系統」並停頓辨識後，淡出左側狀態面板並展開星際穿越
        timers.push(setTimeout(() => {
          if (stage) stage.classList.add('phase-running');
        }, 1700));
        seqStart = performance.now();
      }
      if (rafId == null) startLoop();
    }

    function open(options = {}) {
      if (!stage) {
        stage = buildAwakeningOverlay();
        canvas = document.getElementById('awakening-portal-canvas');
        ctx = canvas.getContext('2d');
        const hmenu = document.getElementById('boot-hmenu');
        const hmenuToggle = document.getElementById('boot-hmenu-toggle');
        if (hmenu && hmenuToggle) {
          hmenuToggle.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = hmenu.classList.toggle('is-open');
            hmenuToggle.setAttribute('aria-expanded', String(isOpen));
          });
          stage.addEventListener('click', (e) => {
            if (!hmenu.contains(e.target) && hmenu.classList.contains('is-open')) {
              hmenu.classList.remove('is-open');
              hmenuToggle.setAttribute('aria-expanded', 'false');
              return;
            }
            if (awaitingGate && !hmenu.contains(e.target)) {
              launchFromGate();
            }
          });
        }
        document.getElementById('boot-enter-btn').addEventListener('click', (e) => {
          e.stopPropagation();
          close();
        });
        document.getElementById('boot-preview-btn').addEventListener('click', (e) => {
          e.stopPropagation();
          if (awaitingGate) {
            launchFromGate();
          } else {
            unlockAwakeningAudio(true);
            runAwakenSequence('DEMO PREVIEW ✓', { skipConsoleMorph: false });
          }
        });
        const launchBtn = document.getElementById('boot-launch-btn');
        if (launchBtn) {
          launchBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            launchFromGate();
          });
        }
        stage.addEventListener('pointerdown', (e) => {
          if (e.target && e.target.closest && e.target.closest('#boot-enter-btn')) return;
          unlockAwakeningAudio(true);
        });
        window.addEventListener('pagehide', stopAwakeningAudio);
        stage.addEventListener('pointermove', (e) => {
          if (runningSequence) return;
          const nx = (e.clientX / Math.max(1, W) - 0.5) * 2;
          const ny = (e.clientY / Math.max(1, H) - 0.5) * 2;
          targetPx = -nx * 14;
          targetPy = -ny * 10;
        });
        const onAwakeResize = () => {
          if (stage && stage.classList.contains('active')) resize();
        };
        window.addEventListener('resize', onAwakeResize);
        window.addEventListener('orientationchange', onAwakeResize);
        if (window.visualViewport) window.visualViewport.addEventListener('resize', onAwakeResize);
        window.addEventListener('keydown', (e) => {
          if (!stage || !stage.classList.contains('active')) return;
          if (e.key === 'Escape') {
            close();
          } else if (awaitingGate && (e.key === 'Enter' || e.key === ' ')) {
            e.preventDefault();
            launchFromGate();
          } else if (runningSequence) {
            unlockAwakeningAudio(true);
          }
        });
      }

      clearTimers();
      stopAwakeningAudio();
      hideReadyGate();
      preloadAwakeningAudio();
      runningSequence = false;
      revealedChrome = false;
      resetWelcomeBanner();
      resetHubTransform();
      stage.classList.remove('phase-running');
      stage.classList.add('active');
      resize();

      const titleEl = document.getElementById('boot-title-text');
      if (titleEl) {
        titleEl.innerHTML = '系統<span>尚未啟動</span>';
        titleEl.classList.remove('is-online', 'is-morphing');
        titleEl.classList.add('is-standby');
      }
      const bar = document.getElementById('boot-progress-bar');
      if (bar) bar.style.width = '22%';
      const hmenu = document.getElementById('boot-hmenu');
      const hmenuToggle = document.getElementById('boot-hmenu-toggle');
      if (hmenu) hmenu.classList.remove('is-open');
      if (hmenuToggle) hmenuToggle.setAttribute('aria-expanded', 'false');
      if (document.activeElement && typeof document.activeElement.blur === 'function') {
        document.activeElement.blur();
      }
      stage.querySelectorAll('.boot-log-line').forEach(l => l.classList.remove('lit'));

      startLoop();

      const apiReady = options.forceSimulate ? true : (document.body.dataset.apiReady === 'true');
      const apiState = document.body.dataset.apiState || 'STANDBY';

      if (apiReady) {
        const badge = apiState === 'ONLINE' ? 'ONLINE ✓' : (apiState === 'REPLAY' ? 'REPLAY' : 'PREVIEW');
        // 由使用者點擊（如右下角 ⌂ 重播鍵）開啟時已有合法手勢，直接完整重播並同步發聲；
        // 首次開頁自動進入時先停在「進入系統」門檻，點一下即解鎖 Chrome/Safari 語音
        if (options.fromUserGesture) {
          runAwakenSequence(badge, { skipConsoleMorph: false });
        } else {
          enterReadyGate(badge);
        }
      } else {
        cipherReveal(document.getElementById('boot-title-text'), 520);
        stage.querySelectorAll('.boot-log-line').forEach((line, idx) => {
          timers.push(setTimeout(() => {
            line.classList.add('lit');
            cipherReveal(line.firstElementChild, 300);
          }, idx * 140));
        });
        const apiEl = document.getElementById('boot-api-status');
        const eyeEl = document.getElementById('boot-eye-status');
        const subText = document.getElementById('boot-sub-text');
        timers.push(setTimeout(() => {
          if (apiEl) { apiEl.textContent = 'NOT SET'; apiEl.className = 'err'; }
          if (eyeEl) { eyeEl.textContent = 'STANDBY'; eyeEl.className = 'err'; }
          if (bar) bar.style.width = '36%';
          if (subText) subText.textContent = '尚未設定環境變數 TAVILY_API_KEY，目前無法執行即時搜尋。請於終端機設定金鑰後重新啟動伺服器。';
        }, 620));

        pollId = setInterval(() => {
          fetch('/api/status', { cache: 'no-store' })
            .then(r => r.ok ? r.json() : null)
            .then(data => {
              if (data && data.ready) {
                document.body.dataset.apiReady = 'true';
                document.body.dataset.apiState = data.state || 'ONLINE';
                const badge = data.state === 'ONLINE' || !data.state ? 'ONLINE ✓' : data.state;
                if (audioCtx && audioCtx.state === 'running') {
                  runAwakenSequence(badge, { skipConsoleMorph: false });
                } else {
                  enterReadyGate(badge);
                }
              }
            })
            .catch(() => {});
        }, 4000);
      }
    }

    return { open, close, unlockAudio: () => unlockAwakeningAudio(true) };
  }

  /* =====================================================================
     4. 全站初始化
     ===================================================================== */
  document.addEventListener('DOMContentLoaded', () => {
    // 記錄本次 URL / 表單輸入的搜尋關鍵字（全站四子分頁跨頁去重，同名只計一次），供神經球隨機排列顯示
    const urlParams = new URLSearchParams(window.location.search);
    recordRecentKeywords(urlParams.get('q') || document.body.dataset.query || '', urlParams.get('keywords') || '');
    document.querySelectorAll('#search-form, #rank-form, #site-form, #image-form').forEach(form => {
      form.addEventListener('submit', () => {
        const qInp = form.querySelector('input[name="q"]');
        const kwInp = form.querySelector('input[name="keywords"]');
        recordRecentKeywords(qInp ? qInp.value : '', kwInp ? kwInp.value : '');
      });
    });

    const activePageName = document.body.dataset.page || '';
    const bgCanvas = document.getElementById('starfield-canvas');
    let bgSky = null;
    if (bgCanvas) {
      bgSky = createCosmicPanorama(bgCanvas);
    }

    // 進頁字體解碼揭幕（DSH 風格：眉標、主標、軌道識別牌與星圖 HUD 徽章快速收斂定格）
    const eyebrow = document.querySelector('main .eyebrow');
    const heroH1 = document.querySelector('main h1');
    const orbitCurrent = document.querySelector('.orbit-current');
    if (eyebrow) cipherReveal(eyebrow, 480);
    if (heroH1) cipherReveal(heroH1, 620);
    if (orbitCurrent) cipherReveal(orbitCurrent, 440);
    document.querySelectorAll('.orbital-hud-badge, .tele-chip').forEach((b, i) => {
      setTimeout(() => cipherReveal(b, 380), i * 110);
    });

    // 子分頁底右常駐：可轉動巨型 3D 神經網絡星球地平線 ＋ 四張環繞衛星分頁 ＋ 360° 全景星海聯動
    const SUB_ORB_TINTS = {
      search: [0.36, 0.90, 0.95],
      pages: [0.98, 0.75, 0.22],
      sites: [0.38, 0.68, 1.0],
      images: [0.78, 0.52, 1.0]
    };
    const SUB_INITIAL_ROTY = {
      search: 0,
      images: Math.PI / 2,
      sites: Math.PI,
      pages: -Math.PI / 2
    };
    const hasPanorama = !!(bgSky && typeof bgSky.setAngles === 'function');
    const horizonGl = document.getElementById('planet-horizon-gl');
    const horizonLabels = document.getElementById('planet-horizon-labels');
    const horizonSats = document.getElementById('planet-horizon-sats');
    let horizonCosmos = null;
    if (horizonGl && activePageName && activePageName !== 'hub') {
      let initRotY = SUB_INITIAL_ROTY[activePageName] != null ? SUB_INITIAL_ROTY[activePageName] : 0;
      // 網站樹模式（手動貼網址）換一個星空角度，和搜尋模式的網站排名區分
      if (activePageName === 'sites' && document.body.dataset.view === 'tree') initRotY = Math.PI * 0.62;
      if (hasPanorama) bgSky.setAngles(initRotY, 0.34, 0, true);
      horizonCosmos = new OrbitalCosmos3D(horizonGl, {
        horizon: true,
        activePage: activePageName,
        initialRotY: initRotY,
        initialRotX: 0.34,
        labelCanvas: horizonLabels,
        satLayer: horizonSats,
        hasDynamicSky: hasPanorama,
        dynamicTint: true,
        tint: SUB_ORB_TINTS[activePageName] || [0.42, 0.90, 1.0],
        onRotate: hasPanorama ? (ry, rx, spd) => bgSky.setAngles(ry, rx, spd) : null
      });
      document.querySelectorAll('[data-turn-horizon]').forEach(btn => {
        btn.addEventListener('click', () => {
          horizonCosmos.turnBy(Number(btn.dataset.turnHorizon) * (Math.PI / 2));
        });
      });
      const turnControls = document.querySelector('.horizon-turn-controls');
      if (turnControls) {
        turnControls.addEventListener('pointerenter', () => { horizonCosmos._dockRevealUntil = Infinity; });
        turnControls.addEventListener('pointerleave', () => { horizonCosmos._dockRevealUntil = performance.now() + 1800; });
        turnControls.addEventListener('focusin', () => { horizonCosmos._dockRevealUntil = performance.now() + 4000; });
      }
    }

    const inlineCanvas = document.getElementById('orbital-globe-inline');
    const inlineLabels = document.getElementById('orbital-labels-inline');
    const inlineSats = document.getElementById('orbital-sats-inline');
    const pendingTransition = window.__mdPageTransition || null;
    let inlineCosmos = null;
    if (inlineCanvas && inlineSats) {
      let hubInitRotY = 0;
      if (pendingTransition && pendingTransition.type === 'to-hub' && pendingTransition.fromSatId) {
        const fromSat = SATELLITES_DEF.find(s => s.id === pendingTransition.fromSatId);
        if (fromSat) hubInitRotY = -fromSat.baseAngle;
      }
      if (hasPanorama && hubInitRotY !== 0) bgSky.setAngles(hubInitRotY, 0.24, 0, true);
      inlineCosmos = new OrbitalCosmos3D(inlineCanvas, {
        initialRotY: hubInitRotY,
        labelCanvas: inlineLabels,
        satLayer: inlineSats,
        stageEl: document.querySelector('.hub-only-main') || inlineCanvas.parentElement,
        hasDynamicSky: hasPanorama,
        dynamicTint: true,
        onRotate: hasPanorama ? (ry, rx, spd) => bgSky.setAngles(ry, rx, spd) : null
      });
      document.querySelectorAll('[data-turn-inline]').forEach(btn => {
        btn.addEventListener('click', () => {
          inlineCosmos.turnBy(Number(btn.dataset.turnInline) * (Math.PI / 2));
        });
      });
    }

    // 執行跨頁抵達動畫（子分頁平滑從放大視窗落地；回到主分頁則從目標分頁鏡頭拉遠銜接回軌道）
    if (document.documentElement.classList.contains('spatial-enter-subpage')) {
      requestAnimationFrame(() => {
        requestAnimationFrame(() => {
          document.documentElement.classList.add('spatial-enter-subpage-go');
          setTimeout(() => {
            document.documentElement.classList.remove('spatial-enter-subpage', 'spatial-enter-subpage-go');
          }, 620);
        });
      });
    } else if (document.documentElement.classList.contains('spatial-enter-hub')) {
      requestAnimationFrame(() => {
        requestAnimationFrame(() => {
          document.documentElement.classList.add('spatial-enter-hub-go');
          setTimeout(() => {
            document.documentElement.classList.remove('spatial-enter-hub', 'spatial-enter-hub-go');
            if (inlineCosmos) inlineCosmos.resize();
          }, 760);
        });
      });
    }

    // 子分頁頁首 Brand 連結改走拉遠回主分頁的空間動畫（保留 Ctrl/Cmd/中鍵開新分頁）
    if (activePageName && activePageName !== 'hub') {
      document.querySelectorAll('header a.brand').forEach(link => {
        link.addEventListener('click', (e) => {
          if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return;
          e.preventDefault();
          spatialNavigateToHub('/', activePageName);
        });
      });
    }

    const awakening = createAwakeningController({ getInlineCosmos: () => inlineCosmos || horizonCosmos });
    document.querySelectorAll('[data-replay-awakening]').forEach(btn => {
      btn.addEventListener('click', () => {
        awakening.unlockAudio();
        awakening.open({ forceSimulate: false, fromUserGesture: true });
      });
    });
    document.querySelectorAll('[data-go-hub]').forEach(btn => {
      btn.addEventListener('click', () => {
        spatialNavigateToHub('/', activePageName);
      });
    });

    const page = document.body.dataset.page || '';
    const hasQuery = !!(document.body.dataset.hasResults === 'true' || new URLSearchParams(window.location.search).get('q'));
    let seen = false;
    try { seen = sessionStorage.getItem('md_awakened') === '1'; } catch (_) {}
    if (page === 'hub' && !hasQuery && !seen) {
      awakening.open({ forceSimulate: false });
    }
  });
})();
