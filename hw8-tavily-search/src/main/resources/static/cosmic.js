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

  // 四個子分頁以寫實全息光學玻璃迷你網頁形式固定在神經球四周；唯有轉動中間神經球才同步 3D 環繞
  const SATELLITES_DEF = [
    {
      id: 'search',
      code: 'HW8 · BASELINE',
      urlLabel: '127.0.0.1/',
      title: '全網主搜尋',
      sub: 'Tavily 即時全網線索探測',
      href: '/',
      color: '#5ce1e6',
      glow: 'rgba(92, 225, 230, 0.48)',
      baseAngle: -0.72,
      elevY: 0.22,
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
      sub: 'P+λK+μV+M 多模態梗圖檢索',
      href: '/images',
      color: '#c084fc',
      glow: 'rgba(192, 132, 252, 0.5)',
      baseAngle: 0.85,
      elevY: 0.18,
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
      glow: 'rgba(96, 165, 250, 0.48)',
      baseAngle: 2.42,
      elevY: -0.24,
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
      glow: 'rgba(251, 191, 36, 0.48)',
      baseAngle: 3.99,
      elevY: -0.22,
      previewHtml: `
        <div class="mini-rank-row"><span>#1</span><span class="mini-rank-bar"><i style="width:92%"></i></span><span>14.4</span></div>
        <div class="mini-rank-row"><span>#2</span><span class="mini-rank-bar"><i style="width:68%"></i></span><span>9.6</span></div>
        <div class="mini-rank-row"><span>#3</span><span class="mini-rank-bar"><i style="width:41%"></i></span><span>5.2</span></div>`
    }
  ];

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

  function warpNavigate(baseHref, satId) {
    const activePage = document.body.dataset.page || '';
    if (satId === 'search' && activePage === 'search') {
      const modal = document.getElementById('hub-modal');
      if (modal) modal.classList.remove('open');
      const form = document.getElementById('search-form');
      const input = document.getElementById('q');
      if (form) form.scrollIntoView({ behavior: 'smooth', block: 'center' });
      if (input) setTimeout(() => input.focus(), 320);
      return;
    }
    const target = buildTargetHref(baseHref);
    const warp = document.getElementById('warp-transition');
    if (warp) {
      warp.classList.add('active');
      setTimeout(() => { window.location.href = target; }, 290);
    } else {
      window.location.href = target;
    }
  }

  /* =====================================================================
     1. 寫實天文深空星空引擎（真實恆星色溫、一等星十字繞射星芒、微弱銀河塵埃與超空間光束）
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
      const rect = canvas.getBoundingClientRect();
      w = Math.max(1, rect.width || window.innerWidth);
      h = Math.max(1, rect.height || window.innerHeight);
      canvas.width = Math.floor(w * dpr);
      canvas.height = Math.floor(h * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }

    function seed() {
      stars.length = 0;
      // 真實天文光譜色溫（O/B 藍白、A 純白、F/G 暖黃、K 微橙）
      const spectral = ['#cadfff', '#e4f0ff', '#ffffff', '#fff5e0', '#ffd8b0', '#b4d6ff'];
      for (let i = 0; i < count; i++) {
        const bright = i < 14; // 少數寫實一等亮星帶四芒繞射星芒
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

      // 柔和寫實銀河塵埃光帶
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
          s.z -= dt * (0.45 + warpSpeed * 2.5);
          if (s.z <= 0.04) {
            s.x = (Math.random() - 0.5) * 2;
            s.y = (Math.random() - 0.5) * 2;
            s.z = 1.45;
            continue;
          }
          const x1 = cx + (s.x / prevZ) * w * 0.45;
          const y1 = cy + (s.y / prevZ) * h * 0.45;
          const x2 = cx + (s.x / s.z) * w * 0.45;
          const y2 = cy + (s.y / s.z) * h * 0.45;
          const alpha = Math.min(1, (1.5 - s.z) * 0.92);
          ctx.strokeStyle = `rgba(182, 236, 255, ${alpha.toFixed(2)})`;
          ctx.lineWidth = Math.max(0.75, (1.5 - s.z) * 1.85);
          ctx.beginPath();
          ctx.moveTo(x1, y1);
          ctx.lineTo(x2, y2);
          ctx.stroke();
        } else {
          const sx = (s.x * 0.5 + 0.5) * w;
          const sy = (s.y * 0.5 + 0.5) * h;
          const tw = 0.52 + 0.48 * Math.sin(now * 0.001 * s.twinkle + s.phase);
          if (s.bright) {
            // 寫實一等星微光暈 + 四芒光學繞射星芒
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
     2. 寫實電影級 3D 行星神經網絡球 ＋ 同步轉動之四張 3D 透視玻璃子分頁
        - 物理恆星光照與明暗半球交界線（Day/Night Terminator）
        - 雙層球核（內層深空神經核 + 外層球面曲率突觸弧線 + 拖尾光纖脈衝）
        - 行星塵埃光環（220 顆星塵微粒）+ 折線光學牽引錨點
        - 四張擬真全息子分頁固定環繞，唯有轉動中間神經球時才同步 3D 環繞轉動
     ===================================================================== */
  class OrbitalCosmos {
    constructor(canvas, opts = {}) {
      this.canvas = canvas;
      this.ctx = canvas.getContext('2d');
      this.mini = !!opts.mini;
      this.satLayer = opts.satLayer || null;
      this.stageEl = opts.stageEl || canvas.parentElement;
      this.dpr = Math.min(window.devicePixelRatio || 1, 2);
      this.w = 1;
      this.h = 1;

      this.rotY = 0;
      this.rotX = 0.22;
      this.velY = 0;
      this.velX = 0;
      this.targetRotY = null;

      this.dragging = false;
      this.dragMoved = 0;
      this.dragX = 0;
      this.dragY = 0;
      this.running = true;

      this.nodes = [];
      this.innerNodes = [];
      this.edges = [];
      this.impulses = [];
      this.ringDust = [];
      this.satEls = [];

      this._buildSphere();
      if (!this.mini && this.satLayer) this._buildSatCards();
      this._bindEvents();
      this.resize();
      this._last = performance.now();
      this._loop = this._loop.bind(this);
      requestAnimationFrame(this._loop);
    }

    turnBy(deltaRad) {
      this.velY = 0;
      const base = this.targetRotY != null ? this.targetRotY : this.rotY;
      this.targetRotY = base + deltaRad;
    }

    _buildSphere() {
      const N = this.mini ? 42 : 94;
      const golden = Math.PI * (3 - Math.sqrt(5));
      for (let i = 0; i < N; i++) {
        const y = 1 - (i / (N - 1)) * 2;
        const r = Math.sqrt(Math.max(0, 1 - y * y));
        const theta = golden * i;
        const x = Math.cos(theta) * r;
        const z = Math.sin(theta) * r;
        const hasLabel = this.mini ? (i % 4 === 0) : (i % 2 === 0 || i < 20);
        this.nodes.push({
          x, y, z,
          label: hasLabel ? MULTILINGUAL_TOKENS[(i * 7) % MULTILINGUAL_TOKENS.length] : '',
          nextFlip: performance.now() + 900 + Math.random() * 3200,
          flipFlash: 0
        });
      }

      // 內層深空神經核（0.62R，製造真實球體內部景深厚度）
      if (!this.mini) {
        const IN = 28;
        for (let i = 0; i < IN; i++) {
          const y = 1 - (i / (IN - 1)) * 2;
          const r = Math.sqrt(Math.max(0, 1 - y * y));
          const theta = golden * i * 1.3;
          this.innerNodes.push({
            x: Math.cos(theta) * r * 0.62,
            y: y * 0.62,
            z: Math.sin(theta) * r * 0.62
          });
        }
      }

      // 球面近鄰曲率神經突觸
      const maxDist = this.mini ? 0.68 : 0.48;
      for (let i = 0; i < N; i++) {
        let deg = 0;
        for (let j = i + 1; j < N; j++) {
          const d = Math.hypot(
            this.nodes[i].x - this.nodes[j].x,
            this.nodes[i].y - this.nodes[j].y,
            this.nodes[i].z - this.nodes[j].z
          );
          if (d < maxDist && deg < 4) {
            this.edges.push([i, j]);
            deg++;
          }
        }
      }

      // 寫實光纖拖尾脈衝
      const impCount = this.mini ? 10 : 32;
      for (let i = 0; i < impCount; i++) {
        this.impulses.push({
          edgeIdx: Math.floor(Math.random() * Math.max(1, this.edges.length)),
          t: Math.random(),
          speed: 0.48 + Math.random() * 0.78,
          color: i % 4 === 0 ? '#fde68a' : (i % 3 === 0 ? '#c4b5fd' : '#7dd3fc')
        });
      }

      // 寫實行星光環星塵微粒（土星環風格細微光塵）
      const dustCount = this.mini ? 60 : 210;
      for (let i = 0; i < dustCount; i++) {
        const band = Math.random();
        this.ringDust.push({
          angle: Math.random() * Math.PI * 2,
          rMul: (this.mini ? 1.35 : 1.36) + band * (this.mini ? 0.45 : 0.96),
          yOff: (Math.random() - 0.5) * 0.06,
          size: 0.45 + Math.random() * 1.15,
          alpha: 0.14 + Math.random() * 0.42
        });
      }
    }

    _buildSatCards() {
      this.satLayer.innerHTML = '';
      this.satEls = SATELLITES_DEF.map(def => {
        const a = document.createElement('a');
        a.className = 'sat-page-card';
        a.href = def.href;
        a.dataset.satId = def.id;
        a.style.setProperty('--sat-color', def.color);
        a.style.setProperty('--sat-glow', def.glow);
        a.innerHTML = `
          <div class="sat-page-bar">
            <span class="sat-dots"><i></i><i></i><i></i></span>
            <span class="sat-url-pill">${def.urlLabel}</span>
          </div>
          <div class="sat-page-body">
            <div class="sat-page-head">
              <span class="sat-page-title">${def.title}</span>
              <span class="sat-page-tag">${def.code}</span>
            </div>
            <div class="sat-page-desc">${def.sub}</div>
            <div class="sat-preview">${def.previewHtml}</div>
            <div class="sat-enter-hint"><span class="sat-status-dot"></span><span>CLICK TO ENTER ↗</span></div>
          </div>`;
        a.addEventListener('click', (e) => {
          e.preventDefault();
          if (this.dragMoved > 8) return;
          warpNavigate(def.href, def.id);
        });
        this.satLayer.appendChild(a);
        return { def, el: a };
      });
    }

    _bindEvents() {
      this._onResize = () => this.resize();
      window.addEventListener('resize', this._onResize);
      if (this.mini) return;

      const target = this.canvas;
      target.addEventListener('pointerdown', (e) => {
        this.dragging = true;
        this.dragMoved = 0;
        this.targetRotY = null;
        this.dragX = e.clientX;
        this.dragY = e.clientY;
        this.velY = 0;
        this.velX = 0;
        target.setPointerCapture(e.pointerId);
      });
      target.addEventListener('pointermove', (e) => {
        if (!this.dragging) return;
        const dx = e.clientX - this.dragX;
        const dy = e.clientY - this.dragY;
        this.dragMoved += Math.hypot(dx, dy);
        this.rotY += dx * 0.0085;
        this.rotX = Math.max(-0.52, Math.min(0.62, this.rotX + dy * 0.005));
        this.velY = dx * 0.0085;
        this.velX = dy * 0.004;
        this.dragX = e.clientX;
        this.dragY = e.clientY;
      });
      const endDrag = () => { this.dragging = false; };
      target.addEventListener('pointerup', endDrag);
      target.addEventListener('pointercancel', endDrag);

      if (this.stageEl) {
        this.stageEl.addEventListener('wheel', (e) => {
          if (Math.abs(e.deltaX) > Math.abs(e.deltaY) || e.shiftKey) {
            e.preventDefault();
            this.targetRotY = null;
            const delta = Math.abs(e.deltaX) > 0 ? e.deltaX : e.deltaY;
            this.rotY += delta * 0.003;
          }
        }, { passive: false });
      }
    }

    resize() {
      const rect = this.canvas.getBoundingClientRect();
      this.w = Math.max(1, rect.width || (this.mini ? 160 : 880));
      this.h = Math.max(1, rect.height || (this.mini ? 160 : 480));
      this.canvas.width = Math.floor(this.w * this.dpr);
      this.canvas.height = Math.floor(this.h * this.dpr);
      this.ctx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    }

    _project(x, y, z, radius, cx, cy) {
      const fov = radius * 4.6;
      const scale = fov / (fov - z * radius);
      return { sx: cx + x * radius * scale, sy: cy + y * radius * scale, scale, z };
    }

    _rotatePoint(x, y, z, rx, ry) {
      const cosY = Math.cos(ry), sinY = Math.sin(ry);
      const x1 = x * cosY + z * sinY;
      const z1 = -x * sinY + z * cosY;
      const cosX = Math.cos(rx), sinX = Math.sin(rx);
      const y2 = y * cosX - z1 * sinX;
      const z2 = y * sinX + z1 * cosX;
      return { x: x1, y: y2, z: z2 };
    }

    _satPos(def) {
      const angle = def.baseAngle + this.rotY;
      const rxOrbit = this.mini ? 1.55 : 2.30;
      const rzOrbit = this.mini ? 1.55 : 1.42;
      const x = Math.sin(angle) * rxOrbit;
      const z = Math.cos(angle) * rzOrbit;
      const y = def.elevY;
      const cosX = Math.cos(this.rotX), sinX = Math.sin(this.rotX);
      const y2 = y * cosX - z * sinX;
      const z2 = y * sinX + z * cosX;
      return { x, y: y2, z: z2, angle };
    }

    _drawPlanetaryRing(ctx, radius, cx, cy, frontHalf) {
      const cosX = Math.cos(this.rotX), sinX = Math.sin(this.rotX);
      ctx.save();

      // 1. 寫實微粒塵埃光環（隨球體旋轉角同步轉動）
      for (const d of this.ringDust) {
        const a = d.angle + this.rotY * 0.4;
        const x = Math.sin(a) * d.rMul;
        const z = Math.cos(a) * (d.rMul * (this.mini ? 1.0 : 0.65));
        const y = d.yOff;
        const y2 = y * cosX - z * sinX;
        const z2 = y * sinX + z * cosX;
        if ((z2 >= 0) !== frontHalf) continue;
        const p = this._project(x, y2, z2, radius, cx, cy);
        ctx.fillStyle = frontHalf ? 'rgba(195, 232, 255, 1)' : 'rgba(130, 175, 235, 1)';
        ctx.globalAlpha = d.alpha * (frontHalf ? 0.9 : 0.45);
        ctx.beginPath();
        ctx.arc(p.sx, p.sy, d.size * p.scale, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.globalAlpha = 1;

      // 2. 雙層細金屬光學軌道線
      const rxOrbit = this.mini ? 1.55 : 2.30;
      const rzOrbit = this.mini ? 1.55 : 1.42;
      const steps = 96;
      for (const scaleBand of [0.97, 1.0]) {
        ctx.beginPath();
        let started = false;
        for (let i = 0; i <= steps; i++) {
          const a = (i / steps) * Math.PI * 2;
          const x = Math.sin(a) * rxOrbit * scaleBand;
          const z = Math.cos(a) * rzOrbit * scaleBand;
          const y2 = -z * sinX;
          const z2 = z * cosX;
          if ((z2 >= 0) !== frontHalf) { started = false; continue; }
          const p = this._project(x, y2, z2, radius, cx, cy);
          if (!started) { ctx.moveTo(p.sx, p.sy); started = true; }
          else ctx.lineTo(p.sx, p.sy);
        }
        ctx.strokeStyle = frontHalf
          ? (scaleBand === 1.0 ? 'rgba(150, 224, 255, 0.32)' : 'rgba(110, 175, 255, 0.14)')
          : 'rgba(100, 150, 225, 0.11)';
        ctx.lineWidth = scaleBand === 1.0 ? 1.15 : 0.7;
        ctx.stroke();
      }

      // 3. 光學牽引折線與錨點（或 mini 模式的發光衛星）
      for (const def of SATELLITES_DEF) {
        const sp3 = this._satPos(def);
        if ((sp3.z >= 0) !== frontHalf) continue;
        const sp = this._project(sp3.x, sp3.y, sp3.z, radius, cx, cy);
        if (this.mini) {
          ctx.fillStyle = def.color;
          ctx.shadowColor = def.color;
          ctx.shadowBlur = 9;
          ctx.beginPath();
          ctx.arc(sp.sx, sp.sy, Math.max(2.0, 2.8 * sp.scale), 0, Math.PI * 2);
          ctx.fill();
          ctx.shadowBlur = 0;
        } else {
          // 從神經球邊緣拉出細膩光學牽引線連往頁面錨點
          const dx = sp.sx - cx, dy = sp.sy - cy;
          const dist = Math.max(1, Math.hypot(dx, dy));
          const sx0 = cx + (dx / dist) * (radius * 1.02);
          const sy0 = cy + (dy / dist) * (radius * 1.02);
          const grad = ctx.createLinearGradient(sx0, sy0, sp.sx, sp.sy);
          grad.addColorStop(0, 'rgba(145, 224, 255, 0.08)');
          grad.addColorStop(1, def.color + (frontHalf ? '88' : '32'));
          ctx.strokeStyle = grad;
          ctx.lineWidth = frontHalf ? 1.1 : 0.7;
          ctx.beginPath();
          ctx.moveTo(sx0, sy0);
          ctx.lineTo(sp.sx, sp.sy);
          ctx.stroke();

          // 球面連結起始微光錨點
          ctx.fillStyle = def.color;
          ctx.globalAlpha = frontHalf ? 0.85 : 0.35;
          ctx.beginPath();
          ctx.arc(sx0, sy0, 2.2, 0, Math.PI * 2);
          ctx.fill();
          ctx.globalAlpha = 1;
        }
      }
      ctx.restore();
    }

    // 繪製寫實球面立體經緯參考細線（讓神經球極具行星真實曲率感）
    _drawLatitudeLongitudeGrid(ctx, radius, cx, cy) {
      ctx.save();
      ctx.strokeStyle = 'rgba(130, 198, 255, 0.10)';
      ctx.lineWidth = 0.65;
      // 3 條緯線
      for (const lat of [-0.5, 0, 0.5]) {
        const rr = Math.sqrt(1 - lat * lat);
        ctx.beginPath();
        let started = false;
        for (let i = 0; i <= 48; i++) {
          const a = (i / 48) * Math.PI * 2;
          const r3 = this._rotatePoint(Math.cos(a) * rr, lat, Math.sin(a) * rr, this.rotX, this.rotY);
          if (r3.z < -0.15) { started = false; continue; }
          const p = this._project(r3.x, r3.y, r3.z, radius, cx, cy);
          if (!started) { ctx.moveTo(p.sx, p.sy); started = true; }
          else ctx.lineTo(p.sx, p.sy);
        }
        ctx.stroke();
      }
      // 4 條經線
      for (let m = 0; m < 4; m++) {
        const lon = (m / 4) * Math.PI;
        ctx.beginPath();
        let started = false;
        for (let i = 0; i <= 48; i++) {
          const t = (i / 48) * Math.PI * 2;
          const x = Math.cos(lon) * Math.sin(t);
          const y = Math.cos(t);
          const z = Math.sin(lon) * Math.sin(t);
          const r3 = this._rotatePoint(x, y, z, this.rotX, this.rotY);
          if (r3.z < -0.15) { started = false; continue; }
          const p = this._project(r3.x, r3.y, r3.z, radius, cx, cy);
          if (!started) { ctx.moveTo(p.sx, p.sy); started = true; }
          else ctx.lineTo(p.sx, p.sy);
        }
        ctx.stroke();
      }
      ctx.restore();
    }

    _loop(now) {
      if (!this.running) return;
      const dt = Math.min(0.05, (now - this._last) / 1000);
      this._last = now;

      if (this.mini) {
        this.rotY += dt * 0.62;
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
          this.rotX = Math.max(-0.52, Math.min(0.62, this.rotX + this.velX));
          this.velY *= 0.91;
          this.velX *= 0.88;
          if (Math.abs(this.velY) < 0.0002) this.velY = 0;
          if (Math.abs(this.velX) < 0.0002) this.velX = 0;
        }
      }

      const ctx = this.ctx;
      const w = this.w, h = this.h;
      ctx.clearRect(0, 0, w, h);

      const cx = w * 0.5;
      const cy = h * 0.5;
      const radius = this.mini
        ? Math.min(w, h) * 0.30
        : Math.min(w * 0.18, h * 0.30);

      // 1. 寫實外層大氣散射光暈（Atmospheric Scattering Halo）
      const atmoOuter = ctx.createRadialGradient(cx, cy, radius * 0.92, cx, cy, radius * 1.48);
      atmoOuter.addColorStop(0, 'rgba(92, 200, 255, 0.28)');
      atmoOuter.addColorStop(0.38, 'rgba(56, 132, 232, 0.12)');
      atmoOuter.addColorStop(1, 'rgba(4, 7, 20, 0)');
      ctx.fillStyle = atmoOuter;
      ctx.beginPath();
      ctx.arc(cx, cy, radius * 1.48, 0, Math.PI * 2);
      ctx.fill();

      // 2. 背後行星塵埃光環與牽引線
      this._drawPlanetaryRing(ctx, radius, cx, cy, false);

      // 3. 寫實行星球體本體（深空海洋藍黑基底 + 左上恆星光反射 + 右下夜半球深邃陰影）
      ctx.save();
      ctx.beginPath();
      ctx.arc(cx, cy, radius, 0, Math.PI * 2);
      ctx.clip();

      const sphereBase = ctx.createRadialGradient(
        cx - radius * 0.36, cy - radius * 0.34, radius * 0.06,
        cx + radius * 0.12, cy + radius * 0.14, radius * 1.18
      );
      sphereBase.addColorStop(0, '#1e4e82');
      sphereBase.addColorStop(0.32, '#0e2850');
      sphereBase.addColorStop(0.68, '#061128');
      sphereBase.addColorStop(1, '#02050f');
      ctx.fillStyle = sphereBase;
      ctx.fillRect(cx - radius, cy - radius, radius * 2, radius * 2);

      // 球體內層深空神經核（視差深度）
      if (this.innerNodes.length) {
        const innerProj = this.innerNodes.map(n => {
          const r3 = this._rotatePoint(n.x, n.y, n.z, this.rotX * 0.85, this.rotY * 0.82);
          return this._project(r3.x, r3.y, r3.z, radius, cx, cy);
        });
        ctx.strokeStyle = 'rgba(104, 172, 255, 0.10)';
        ctx.lineWidth = 0.6;
        for (let i = 0; i < innerProj.length; i++) {
          for (let j = i + 1; j < innerProj.length; j++) {
            const d = Math.hypot(innerProj[i].sx - innerProj[j].sx, innerProj[i].sy - innerProj[j].sy);
            if (d < radius * 0.58) {
              ctx.beginPath();
              ctx.moveTo(innerProj[i].sx, innerProj[i].sy);
              ctx.lineTo(innerProj[j].sx, innerProj[j].sy);
              ctx.stroke();
            }
          }
        }
      }

      // 寫實球面曲率經緯線
      if (!this.mini) this._drawLatitudeLongitudeGrid(ctx, radius, cx, cy);

      // 內層 Fresnel 大氣輝光（左上向陽面亮青、右下陰影面幽藍）
      const rimGrad = ctx.createRadialGradient(
        cx - radius * 0.12, cy - radius * 0.12, radius * 0.72,
        cx, cy, radius
      );
      rimGrad.addColorStop(0, 'rgba(92, 225, 230, 0)');
      rimGrad.addColorStop(0.75, 'rgba(84, 198, 255, 0.14)');
      rimGrad.addColorStop(1, 'rgba(164, 240, 255, 0.52)');
      ctx.fillStyle = rimGrad;
      ctx.fillRect(cx - radius, cy - radius, radius * 2, radius * 2);

      // 恆星高光月牙反光（左上角細膩鏡面大氣亮邊）
      const sunRim = ctx.createRadialGradient(
        cx - radius * 0.62, cy - radius * 0.56, radius * 0.05,
        cx - radius * 0.45, cy - radius * 0.42, radius * 0.72
      );
      sunRim.addColorStop(0, 'rgba(220, 246, 255, 0.24)');
      sunRim.addColorStop(1, 'rgba(220, 246, 255, 0)');
      ctx.fillStyle = sunRim;
      ctx.fillRect(cx - radius, cy - radius, radius * 2, radius * 2);
      ctx.restore();

      // 球體外緣極細大氣線
      ctx.strokeStyle = 'rgba(150, 228, 255, 0.42)';
      ctx.lineWidth = this.mini ? 1.0 : 1.25;
      ctx.beginPath();
      ctx.arc(cx, cy, radius, 0, Math.PI * 2);
      ctx.stroke();

      // 4. 投影外層神經節點並持續變換多國語言文字
      const projected = new Array(this.nodes.length);
      for (let i = 0; i < this.nodes.length; i++) {
        const n = this.nodes[i];
        if (n.label && now >= n.nextFlip) {
          n.label = MULTILINGUAL_TOKENS[Math.floor(Math.random() * MULTILINGUAL_TOKENS.length)];
          n.nextFlip = now + (this.mini ? 1100 : 1500) + Math.random() * 2800;
          n.flipFlash = 1.0;
        }
        if (n.flipFlash > 0) n.flipFlash = Math.max(0, n.flipFlash - dt * 2.5);
        const r3 = this._rotatePoint(n.x, n.y, n.z, this.rotX, this.rotY);
        const p = this._project(r3.x, r3.y, r3.z, radius, cx, cy);
        projected[i] = { ...p, rx: r3.x, ry: r3.y, rz: r3.z, node: n };
      }

      // 5. 沿球面曲率微彎的神經突觸弧線
      for (let e = 0; e < this.edges.length; e++) {
        const a = projected[this.edges[e][0]];
        const b = projected[this.edges[e][1]];
        const avgZ = (a.z + b.z) * 0.5;
        if (avgZ < -0.55) continue;
        const alpha = Math.max(0.05, (avgZ + 1.05) * 0.23);
        // 球面中點外推 1.06 製造真實弧面貼合感
        const mx = (a.rx + b.rx) * 0.53;
        const my = (a.ry + b.ry) * 0.53;
        const mz = (a.rz + b.rz) * 0.53;
        const mp = this._project(mx, my, mz, radius, cx, cy);

        ctx.strokeStyle = avgZ > 0.12
          ? `rgba(128, 224, 255, ${alpha.toFixed(2)})`
          : `rgba(110, 152, 240, ${(alpha * 0.6).toFixed(2)})`;
        ctx.lineWidth = avgZ > 0.25 ? 0.9 : 0.55;
        ctx.beginPath();
        ctx.moveTo(a.sx, a.sy);
        ctx.quadraticCurveTo(mp.sx, mp.sy, b.sx, b.sy);
        ctx.stroke();
      }

      // 6. 寫實光纖拖尾神經脈衝（頭亮尾漸隱）
      for (const imp of this.impulses) {
        if (!this.edges.length) break;
        imp.t += dt * imp.speed;
        if (imp.t >= 1) {
          imp.t = 0;
          imp.edgeIdx = Math.floor(Math.random() * this.edges.length);
        }
        const edge = this.edges[imp.edgeIdx];
        const a = projected[edge[0]];
        const b = projected[edge[1]];
        const iz = a.z + (b.z - a.z) * imp.t;
        if (iz < -0.22) continue;
        const t0 = Math.max(0, imp.t - 0.22);
        const x0 = a.sx + (b.sx - a.sx) * t0;
        const y0 = a.sy + (b.sy - a.sy) * t0;
        const x1 = a.sx + (b.sx - a.sx) * imp.t;
        const y1 = a.sy + (b.sy - a.sy) * imp.t;

        const tg = ctx.createLinearGradient(x0, y0, x1, y1);
        tg.addColorStop(0, 'rgba(125, 211, 252, 0)');
        tg.addColorStop(1, imp.color);
        ctx.strokeStyle = tg;
        ctx.lineWidth = this.mini ? 1.2 : 1.9;
        ctx.globalAlpha = Math.min(1, (iz + 0.55) * 0.95);
        ctx.beginPath();
        ctx.moveTo(x0, y0);
        ctx.lineTo(x1, y1);
        ctx.stroke();

        ctx.fillStyle = '#ffffff';
        ctx.beginPath();
        ctx.arc(x1, y1, this.mini ? 1.1 : 1.65, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.globalAlpha = 1;

      // 7. 依深度繪製神經節點與寫實微光多國文字
      const order = projected.slice().sort((u, v) => u.z - v.z);
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      for (const p of order) {
        const depthNorm = (p.z + 1) * 0.5;
        const n = p.node;
        // 夜間半球（右下角）的節點反而微亮如地球城市夜景燈火
        const nightBoost = (p.rx > 0 && p.ry > 0) ? 0.14 : 0;
        const dotR = (this.mini ? 1.0 : 1.75) * (0.5 + depthNorm * 0.8);
        ctx.fillStyle = n.flipFlash > 0.2
          ? `rgba(255, 245, 200, ${(0.5 + depthNorm * 0.5).toFixed(2)})`
          : `rgba(155, 232, 255, ${Math.min(1, 0.24 + depthNorm * 0.72 + nightBoost).toFixed(2)})`;
        ctx.beginPath();
        ctx.arc(p.sx, p.sy, dotR, 0, Math.PI * 2);
        ctx.fill();

        if (n.label) {
          const fontSize = (this.mini ? 5.8 : 9.8) * (0.64 + depthNorm * 0.56);
          ctx.font = `${depthNorm > 0.65 ? '600 ' : ''}${fontSize.toFixed(1)}px "Inter","Noto Sans TC",sans-serif`;
          const alpha = Math.min(1, 0.14 + depthNorm * 0.84 + nightBoost * 0.5);
          if (!this.mini && depthNorm > 0.72) {
            ctx.shadowColor = n.flipFlash > 0.15 ? 'rgba(255, 235, 160, 0.85)' : 'rgba(92, 225, 230, 0.65)';
            ctx.shadowBlur = 8;
          }
          if (n.flipFlash > 0.15) {
            ctx.fillStyle = `rgba(255, 248, 210, ${alpha.toFixed(2)})`;
          } else if (depthNorm > 0.68) {
            ctx.fillStyle = `rgba(235, 249, 255, ${alpha.toFixed(2)})`;
          } else {
            ctx.fillStyle = `rgba(148, 198, 248, ${alpha.toFixed(2)})`;
          }
          ctx.fillText(n.label, p.sx, p.sy - (this.mini ? 3.5 : 8));
          ctx.shadowBlur = 0;
        }
      }

      // 8. 前方行星塵埃光環與牽引線
      this._drawPlanetaryRing(ctx, radius, cx, cy, true);

      // 9. 更新四張寫實 3D 透視玻璃子分頁（真實 rotateY 傾角 + 景深模糊 + 與球體完全同步）
      if (!this.mini && this.satEls.length) {
        for (const item of this.satEls) {
          const sp3 = this._satPos(item.def);
          const sp = this._project(sp3.x, sp3.y, sp3.z, radius, cx, cy);
          const padX = Math.min(116, w * 0.16);
          const padY = 92;
          const clampedX = Math.max(padX, Math.min(w - padX, sp.sx));
          const clampedY = Math.max(padY, Math.min(h - padY, sp.sy));
          const depthNorm = Math.max(0, Math.min(1, (sp3.z + 1.5) / 3.0));
          const cardScale = 0.78 + depthNorm * 0.27;
          const isFront = sp3.z >= 0;
          // 依卡片相對球心水平位移產生自然 3D 側傾角（朝向球體中心微彎）
          const yawDeg = -Math.max(-24, Math.min(24, (sp3.x / 2.3) * 22));
          const depthBlur = isFront ? 0 : ((1 - depthNorm) * 1.4);
          const bright = 0.76 + depthNorm * 0.28;

          item.el.style.transform =
            `translate(${clampedX.toFixed(1)}px, ${clampedY.toFixed(1)}px) translate(-50%, -50%) perspective(900px) rotateY(${yawDeg.toFixed(1)}deg) scale(${cardScale.toFixed(3)})`;
          item.el.style.opacity = (0.58 + depthNorm * 0.42).toFixed(2);
          item.el.style.filter = depthBlur > 0.15
            ? `blur(${depthBlur.toFixed(2)}px) brightness(${bright.toFixed(2)})`
            : `brightness(${bright.toFixed(2)})`;
          item.el.style.zIndex = isFront ? String(12 + Math.round(depthNorm * 8)) : String(2 + Math.round(depthNorm * 4));
        }
      }

      requestAnimationFrame(this._loop);
    }

    stop() {
      this.running = false;
      window.removeEventListener('resize', this._onResize);
    }
  }

  /* =====================================================================
     3. 銀白星際觀測者四幕覺醒演出（DSH 終端握手 → Codex 光掃色散 → 睜眼星瞳鏡頭光暈 → 穿梭進瞳孔）
     ===================================================================== */
  function buildAwakeningOverlay() {
    const el = document.createElement('div');
    el.id = 'awakening-stage';
    el.innerHTML = `
      <button type="button" class="awakening-skip" id="awakening-skip-btn">SKIP [ESC]</button>
      <div class="awakening-bloom"></div>
      <div id="awakening-camera">
        <canvas id="awakening-stars"></canvas>
        <div class="dsh-grid"></div>
        <div class="dsh-frame"></div>
        <div class="codex-scanline"></div>

        <aside class="boot-console" aria-live="polite">
          <div class="boot-kicker">DSH-BOOT // MEMEDETECTIVE NEURAL OS</div>
          <h2 class="boot-title">觀測者<span>神經覺醒</span></h2>
          <p class="boot-sub" id="boot-sub-text">正在檢核後端 API 金鑰與星軌神經網路狀態。唯有成功連接 API，觀測者之眼方會開啟。</p>
          <div class="boot-card">
            <div class="boot-log-line" data-step="1"><span>[01] STARFIELD OPTICS</span><span class="ok">LOCKED</span></div>
            <div class="boot-log-line" data-step="2"><span>[02] MULTILINGUAL NEURAL GLOBE</span><span class="ok">READY</span></div>
            <div class="boot-log-line" data-step="3"><span>[03] 4-PAGE ORBITAL ARRAY</span><span class="ok">STANDBY</span></div>
            <div class="boot-log-line" data-step="4"><span>[04] TAVILY_API_KEY UPLINK</span><span id="boot-api-status" class="warn">CHECKING…</span></div>
            <div class="boot-log-line" data-step="5"><span>[05] OCULAR NEURAL PORTAL</span><span id="boot-eye-status" class="err">CLOSED</span></div>
            <div class="boot-progress-wrap"><div class="boot-progress-bar" id="boot-progress-bar"></div></div>
          </div>
          <div class="boot-actions" id="boot-actions">
            <button type="button" id="boot-preview-btn">⚡ 模擬接通並預覽睜眼穿梭</button>
            <button type="button" class="ghost" id="boot-enter-btn">直接進入搜尋介面</button>
          </div>
        </aside>

        <section class="watcher-stage" aria-hidden="true">
          <div class="watcher-wrap" id="watcher-wrap">
            <img class="watcher-portrait watcher-img-closed" src="/img/watcher-closed.jpg" alt="">
            <img class="watcher-portrait watcher-img-open" src="/img/watcher-open.jpg" alt="">

            <!-- 電影級水平變形鏡頭光暈（Anamorphic Flare） -->
            <div class="anamorphic-flare"></div>

            <!-- 睜眼後在冰藍星瞳正中央映照出的即時多語文字神經行星與四顆衛星 -->
            <div class="eye-cosmos-box" id="eye-cosmos-box">
              <canvas id="eye-cosmos-canvas"></canvas>
            </div>

            <!-- Codex 風格精密星軌 HUD 準星（鎖定主眼瞳孔 454.5, 439.9） -->
            <svg class="watcher-hud-svg" viewBox="0 0 1000 1000" xmlns="http://www.w3.org/2000/svg">
              <defs>
                <linearGradient id="hudCyan" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stop-color="#e0f7ff"/>
                  <stop offset="50%" stop-color="#5ce1e6"/>
                  <stop offset="100%" stop-color="#c084fc"/>
                </linearGradient>
              </defs>
              <g class="eye-reticle-spin" opacity="0.45">
                <circle cx="454.5" cy="439.9" r="96" fill="none" stroke="url(#hudCyan)" stroke-width="1.1" stroke-dasharray="6 10"/>
                <circle cx="454.5" cy="439.9" r="134" fill="none" stroke="#60a5fa" stroke-width="0.85" stroke-dasharray="28 14 4 14"/>
              </g>
              <g class="eye-reticle-spin-rev" opacity="0.42">
                <circle cx="454.5" cy="439.9" r="68" fill="none" stroke="#c084fc" stroke-width="0.95" stroke-dasharray="12 8"/>
                <line x1="340" y1="439.9" x2="375" y2="439.9" stroke="#5ce1e6" stroke-width="1.1"/>
                <line x1="534" y1="439.9" x2="569" y2="439.9" stroke="#5ce1e6" stroke-width="1.1"/>
              </g>
              <text x="454.5" y="286" text-anchor="middle" fill="rgba(165,232,255,0.82)" font-family="monospace" font-size="14" letter-spacing="3" id="watcher-eye-tag">OCULAR CORE // CLOSED</text>
            </svg>
          </div>
        </section>
      </div>
    `;
    document.body.appendChild(el);
    return el;
  }

  function createAwakeningController() {
    let stage = null;
    let starCtrl = null;
    let eyeCosmos = null;
    let timers = [];
    let pollId = null;
    let runningSequence = false;

    function clearTimers() {
      timers.forEach(t => clearTimeout(t));
      timers = [];
      if (pollId) { clearInterval(pollId); pollId = null; }
    }

    function alignCameraToEye() {
      const box = document.getElementById('eye-cosmos-box');
      const cam = document.getElementById('awakening-camera');
      const bloom = stage ? stage.querySelector('.awakening-bloom') : null;
      if (!box || !cam) return;
      const r = box.getBoundingClientRect();
      const ox = ((r.left + r.width * 0.5) / Math.max(1, window.innerWidth)) * 100;
      const oy = ((r.top + r.height * 0.5) / Math.max(1, window.innerHeight)) * 100;
      cam.style.transformOrigin = `${ox.toFixed(2)}% ${oy.toFixed(2)}%`;
      if (bloom) {
        bloom.style.background = `radial-gradient(circle at ${ox.toFixed(2)}% ${oy.toFixed(2)}%, #ffffff 0%, rgba(165, 243, 252, 0.94) 26%, rgba(56, 189, 248, 0.45) 56%, rgba(4, 7, 20, 0) 88%)`;
      }
      if (starCtrl) starCtrl.setOrigin(ox / 100, oy / 100);
    }

    function close() {
      clearTimers();
      runningSequence = false;
      if (starCtrl) { starCtrl.stop(); starCtrl = null; }
      if (eyeCosmos) { eyeCosmos.stop(); eyeCosmos = null; }
      if (stage) {
        stage.classList.remove('active', 'lines-drawn', 'phase-scan', 'phase-glitch', 'eye-open', 'phase-open', 'phase-dive', 'phase-bloom');
      }
      try { sessionStorage.setItem('md_awakened', '1'); } catch (_) {}
    }

    function runAwakenSequence(labelText) {
      if (!stage || runningSequence) return;
      runningSequence = true;
      clearTimers();

      const apiEl = document.getElementById('boot-api-status');
      const eyeEl = document.getElementById('boot-eye-status');
      const bar = document.getElementById('boot-progress-bar');
      const eyeTag = document.getElementById('watcher-eye-tag');
      const subText = document.getElementById('boot-sub-text');
      const actions = document.getElementById('boot-actions');

      if (actions) actions.style.opacity = '0.35';
      if (subText) subText.textContent = '已接收 API 金鑰握手信號，正在同步星軌神經核心並喚醒觀測者之眼…';

      stage.querySelectorAll('.boot-log-line').forEach((line, idx) => {
        timers.push(setTimeout(() => line.classList.add('lit'), idx * 140));
      });
      timers.push(setTimeout(() => stage.classList.add('lines-drawn'), 80));

      timers.push(setTimeout(() => {
        if (apiEl) { apiEl.textContent = labelText || 'ONLINE ✓'; apiEl.className = 'ok'; }
        if (bar) bar.style.width = '58%';
      }, 650));

      timers.push(setTimeout(() => {
        stage.classList.add('phase-scan', 'phase-glitch');
        if (eyeEl) { eyeEl.textContent = 'AWAKENING…'; eyeEl.className = 'warn'; }
        if (eyeTag) eyeTag.textContent = 'OPTIC MATRIX // RESONATING';
        if (bar) bar.style.width = '84%';
      }, 1250));

      timers.push(setTimeout(() => {
        stage.classList.remove('phase-glitch');
        stage.classList.add('eye-open', 'phase-open');
        if (eyeEl) { eyeEl.textContent = 'OPEN · PLANET LOCKED'; eyeEl.className = 'ok'; }
        if (eyeTag) eyeTag.textContent = 'OCULAR UNIVERSE // ACTIVE';
        if (bar) bar.style.width = '100%';
        const eyeCanvas = document.getElementById('eye-cosmos-canvas');
        if (eyeCanvas && !eyeCosmos) eyeCosmos = new OrbitalCosmos(eyeCanvas, { mini: true });
      }, 2050));

      timers.push(setTimeout(() => {
        alignCameraToEye();
        if (starCtrl) starCtrl.setWarp(1.55);
        stage.classList.add('phase-dive');
      }, 3650));

      timers.push(setTimeout(() => {
        stage.classList.add('phase-bloom');
      }, 4400));

      timers.push(setTimeout(() => {
        close();
      }, 4900));
    }

    function open(options = {}) {
      if (!stage) {
        stage = buildAwakeningOverlay();
        document.getElementById('awakening-skip-btn').addEventListener('click', close);
        document.getElementById('boot-enter-btn').addEventListener('click', close);
        document.getElementById('boot-preview-btn').addEventListener('click', () => {
          runAwakenSequence('DEMO PREVIEW ✓');
        });
        window.addEventListener('keydown', (e) => {
          if (e.key === 'Escape' && stage && stage.classList.contains('active')) close();
        });
      }
      clearTimers();
      runningSequence = false;
      stage.classList.remove('lines-drawn', 'phase-scan', 'phase-glitch', 'eye-open', 'phase-open', 'phase-dive', 'phase-bloom');
      stage.classList.add('active');

      const eyeTag = document.getElementById('watcher-eye-tag');
      if (eyeTag) eyeTag.textContent = 'OCULAR CORE // CLOSED';
      const bar = document.getElementById('boot-progress-bar');
      if (bar) bar.style.width = '22%';
      const actions = document.getElementById('boot-actions');
      if (actions) actions.style.opacity = '1';
      stage.querySelectorAll('.boot-log-line').forEach(l => l.classList.remove('lit'));

      const starCanvas = document.getElementById('awakening-stars');
      if (starCtrl) starCtrl.stop();
      starCtrl = createStarfield(starCanvas, { count: 220, originX: 0.65, originY: 0.46 });

      const apiReady = options.forceSimulate ? true : (document.body.dataset.apiReady === 'true');
      const apiState = document.body.dataset.apiState || 'STANDBY';

      if (apiReady) {
        const badge = options.forceSimulate
          ? (apiState === 'ONLINE' ? 'ONLINE ✓' : 'REPLAY / PREVIEW ✓')
          : (apiState === 'REPLAY' ? 'DEMO REPLAY ✓' : 'ONLINE ✓');
        runAwakenSequence(badge);
      } else {
        timers.push(setTimeout(() => stage.classList.add('lines-drawn'), 80));
        stage.querySelectorAll('.boot-log-line').forEach((line, idx) => {
          timers.push(setTimeout(() => line.classList.add('lit'), idx * 180));
        });
        const apiEl = document.getElementById('boot-api-status');
        const eyeEl = document.getElementById('boot-eye-status');
        const subText = document.getElementById('boot-sub-text');
        timers.push(setTimeout(() => {
          if (apiEl) { apiEl.textContent = 'MISSING KEY [STANDBY]'; apiEl.className = 'err'; }
          if (eyeEl) { eyeEl.textContent = 'LOCKED · CLOSED'; eyeEl.className = 'err'; }
          if (bar) bar.style.width = '36%';
          if (subText) subText.textContent = '尚未偵測到 TAVILY_API_KEY，右側觀測者保持閉眼待機。請於終端機設定金鑰後重啟，或點擊下方預覽喚醒動畫。';
        }, 720));

        pollId = setInterval(() => {
          fetch('/api/status', { cache: 'no-store' })
            .then(r => r.ok ? r.json() : null)
            .then(data => {
              if (data && data.ready) {
                document.body.dataset.apiReady = 'true';
                document.body.dataset.apiState = data.state || 'ONLINE';
                runAwakenSequence((data.state || 'ONLINE') + ' ✓');
              }
            })
            .catch(() => {});
        }, 4000);
      }
    }

    return { open, close };
  }

  /* =====================================================================
     4. 全站初始化
     ===================================================================== */
  document.addEventListener('DOMContentLoaded', () => {
    const bgCanvas = document.getElementById('starfield-canvas');
    if (bgCanvas) createStarfield(bgCanvas, { count: 220 });

    const inlineCanvas = document.getElementById('orbital-globe-inline');
    const inlineSats = document.getElementById('orbital-sats-inline');
    let inlineCosmos = null;
    if (inlineCanvas && inlineSats) {
      inlineCosmos = new OrbitalCosmos(inlineCanvas, { satLayer: inlineSats });
      document.querySelectorAll('[data-turn-inline]').forEach(btn => {
        btn.addEventListener('click', () => {
          inlineCosmos.turnBy(Number(btn.dataset.turnInline) * (Math.PI / 2));
        });
      });
    }

    const hubModal = document.getElementById('hub-modal');
    let modalCosmos = null;
    function openHubModal() {
      if (!hubModal) return;
      hubModal.classList.add('open');
      const mc = document.getElementById('orbital-globe-modal');
      const ms = document.getElementById('orbital-sats-modal');
      if (mc && ms && !modalCosmos) {
        modalCosmos = new OrbitalCosmos(mc, { satLayer: ms });
        document.querySelectorAll('[data-turn-modal]').forEach(btn => {
          btn.addEventListener('click', () => {
            modalCosmos.turnBy(Number(btn.dataset.turnModal) * (Math.PI / 2));
          });
        });
      } else if (modalCosmos) {
        modalCosmos.resize();
      }
    }
    function closeHubModal() {
      if (hubModal) hubModal.classList.remove('open');
    }
    document.querySelectorAll('[data-open-hub]').forEach(btn => btn.addEventListener('click', openHubModal));
    const closeHubBtn = document.getElementById('hub-modal-close');
    if (closeHubBtn) closeHubBtn.addEventListener('click', closeHubModal);
    if (hubModal) {
      hubModal.addEventListener('click', (e) => { if (e.target === hubModal) closeHubModal(); });
      window.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeHubModal(); });
    }

    const awakening = createAwakeningController();
    document.querySelectorAll('[data-replay-awakening]').forEach(btn => {
      btn.addEventListener('click', () => awakening.open({ forceSimulate: false }));
    });

    const page = document.body.dataset.page || '';
    const hasQuery = !!(document.body.dataset.hasResults === 'true' || new URLSearchParams(window.location.search).get('q'));
    let seen = false;
    try { seen = sessionStorage.getItem('md_awakened') === '1'; } catch (_) {}
    if (page === 'search' && !hasQuery && !seen) {
      awakening.open({ forceSimulate: false });
    }
  });
})();
