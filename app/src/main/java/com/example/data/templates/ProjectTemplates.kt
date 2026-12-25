package com.example.data.templates

import com.example.data.model.ProjectTemplateType

data class StarterTemplate(
    val id: String,
    val type: ProjectTemplateType,
    val name: String,
    val description: String,
    val category: String,
    val entryFile: String,
    val files: List<Triple<String, String, String>>, // (path, language, content)
)

object ProjectTemplates {
    val all: List<StarterTemplate> = listOf(
        StarterTemplate(
            id = "tpl_landing",
            type = ProjectTemplateType.LANDING,
            name = "Neon SaaS Landing",
            description = "Responsive futuristic product landing page with hero, stats, and interactive pricing toggle.",
            category = "Web App",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>NovaPulse Studio</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <header class="nav">
    <div class="logo"><span>&#9670;</span> NovaPulse</div>
    <button id="togglePlan" class="pill-btn">Monthly / Yearly</button>
  </header>
  <main class="hero">
    <div class="badge">AI-NATIVE WORKFLOW</div>
    <h1>Ship bold interfaces in minutes.</h1>
    <p>Design, code, and preview responsive apps right from your pocket with glowing precision.</p>
    <div class="cta-row">
      <button class="btn-primary" id="launchBtn">Start Building</button>
      <button class="btn-ghost" id="demoBtn">View Metrics</button>
    </div>
    <section class="stats">
      <div class="card"><strong id="priceTag">${'$'}19/mo</strong><span>Pro Plan</span></div>
      <div class="card"><strong>99.9%</strong><span>Uptime</span></div>
      <div class="card"><strong id="buildCount">142</strong><span>Builds Today</span></div>
    </section>
  </main>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """* { box-sizing: border-box; margin: 0; padding: 0; }
body {
  font-family: system-ui, -apple-system, sans-serif;
  background: radial-gradient(circle at top right, #2e1065, #070a14 55%);
  color: #f1f5f9;
  min-height: 100vh;
  padding: 20px;
}
.nav { display: flex; justify-content: space-between; align-items: center; margin-bottom: 42px; }
.logo { font-weight: 800; font-size: 1.2rem; letter-spacing: -0.02em; }
.logo span { color: #22d3ee; }
.pill-btn, .btn-ghost {
  background: rgba(255,255,255,0.06);
  color: #e2e8f0;
  border: 1px solid rgba(148,163,184,0.28);
  padding: 10px 14px;
  border-radius: 999px;
  font-weight: 600;
  cursor: pointer;
}
.badge {
  display: inline-block;
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 0.72rem;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: #22d3ee;
  background: rgba(34,211,238,0.12);
  border: 1px solid rgba(34,211,238,0.35);
  margin-bottom: 18px;
}
h1 { font-size: 2.3rem; line-height: 1.1; margin-bottom: 14px; }
p { color: #94a3b8; line-height: 1.6; max-width: 520px; margin-bottom: 24px; }
.cta-row { display: flex; gap: 12px; flex-wrap: wrap; margin-bottom: 36px; }
.btn-primary {
  background: linear-gradient(135deg, #8b5cf6, #22d3ee);
  color: #060811;
  border: none;
  padding: 12px 22px;
  border-radius: 12px;
  font-weight: 800;
  cursor: pointer;
}
.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(110px, 1fr)); gap: 12px; }
.card {
  background: rgba(16,22,38,0.85);
  border: 1px solid #232f4f;
  border-radius: 16px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.card strong { font-size: 1.35rem; color: #22d3ee; }
.card span { font-size: 0.8rem; color: #94a3b8; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """let yearly = false;
let builds = 142;

document.getElementById('togglePlan').addEventListener('click', () => {
  yearly = !yearly;
  document.getElementById('priceTag').textContent = yearly ? '${'$'}15/mo' : '${'$'}19/mo';
});

document.getElementById('launchBtn').addEventListener('click', () => {
  builds += 1;
  document.getElementById('buildCount').textContent = builds;
});

document.getElementById('demoBtn').addEventListener('click', () => {
  alert('Active builds today: ' + builds + ' (' + (yearly ? 'Yearly' : 'Monthly') + ' plan)');
});"""
                ),
            )
        ),
        StarterTemplate(
            id = "tpl_portfolio",
            type = ProjectTemplateType.PORTFOLIO,
            name = "Developer Portfolio",
            description = "Clean dark developer bio card with skills filter and project showcase.",
            category = "Portfolio",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Dev Portfolio</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="container">
    <div class="avatar">MC</div>
    <h1>Maya Chen</h1>
    <p class="subtitle">Full-Stack Engineer &amp; Creative Coder</p>
    <div class="filters">
      <button class="chip active" data-filter="all">All</button>
      <button class="chip" data-filter="web">Web</button>
      <button class="chip" data-filter="ai">AI</button>
    </div>
    <div id="grid" class="grid"></div>
  </div>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """body { margin: 0; font-family: system-ui, sans-serif; background: #070a14; color: #f8fafc; padding: 24px; }
.container { max-width: 640px; margin: 0 auto; text-align: center; }
.avatar {
  width: 72px; height: 72px; margin: 0 auto 14px; border-radius: 22px;
  background: linear-gradient(135deg, #8b5cf6, #3b82f6, #22d3ee);
  display: flex; align-items: center; justify-content: center;
  font-weight: 800; font-size: 1.4rem; color: #060811;
}
.subtitle { color: #94a3b8; margin-bottom: 20px; }
.filters { display: flex; justify-content: center; gap: 8px; margin-bottom: 24px; }
.chip { background: #11182c; color: #cbd5e1; border: 1px solid #263354; padding: 8px 16px; border-radius: 999px; cursor: pointer; }
.chip.active { background: #8b5cf6; color: #fff; border-color: #8b5cf6; }
.grid { display: grid; gap: 12px; text-align: left; }
.item { background: #0f1629; border: 1px solid #223052; padding: 16px; border-radius: 14px; }
.item h3 { margin: 0 0 6px; color: #22d3ee; }
.item p { margin: 0; color: #94a3b8; font-size: 0.9rem; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """const projects = [
  { title: 'Pulse IDE', cat: 'web', desc: 'Lightweight mobile browser code playground.' },
  { title: 'Echo Summarizer', cat: 'ai', desc: 'Real-time technical documentation assistant.' },
  { title: 'GridMotion UI', cat: 'web', desc: 'Accessible dark design tokens for fast apps.' }
];
const grid = document.getElementById('grid');
function render(filter) {
  grid.innerHTML = projects
    .filter(p => filter === 'all' || p.cat === filter)
    .map(p => `<div class="item"><h3>${'$'}{p.title}</h3><p>${'$'}{p.desc}</p></div>`)
    .join('');
}
document.querySelectorAll('.chip').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.chip').forEach(c => c.classList.remove('active'));
    btn.classList.add('active');
    render(btn.dataset.filter);
  });
});
render('all');"""
                ),
            )
        ),
        StarterTemplate(
            id = "tpl_calc",
            type = ProjectTemplateType.CALCULATOR,
            name = "Cyber Calculator",
            description = "Touch-friendly neon glass calculator with live expression display.",
            category = "Utility",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Cyber Calculator</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="calc">
    <div id="display" class="display">0</div>
    <div class="keys">
      <button class="fn" data-k="C">C</button>
      <button class="fn" data-k="(">(</button>
      <button class="fn" data-k=")">)</button>
      <button class="op" data-k="/">÷</button>
      <button data-k="7">7</button><button data-k="8">8</button><button data-k="9">9</button>
      <button class="op" data-k="*">×</button>
      <button data-k="4">4</button><button data-k="5">5</button><button data-k="6">6</button>
      <button class="op" data-k="-">−</button>
      <button data-k="1">1</button><button data-k="2">2</button><button data-k="3">3</button>
      <button class="op" data-k="+">+</button>
      <button class="zero" data-k="0">0</button><button data-k=".">.</button>
      <button class="eq" data-k="=">=</button>
    </div>
  </div>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """body { margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center; background: #060811; font-family: system-ui, sans-serif; }
.calc { width: 300px; background: #0f1629; border: 1px solid #263458; border-radius: 24px; padding: 18px; }
.display { background: #080d1a; color: #22d3ee; text-align: right; font-size: 2rem; font-weight: 700; padding: 18px; border-radius: 16px; margin-bottom: 14px; overflow: hidden; }
.keys { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
button { height: 54px; border: none; border-radius: 14px; background: #18223d; color: #f1f5f9; font-size: 1.2rem; font-weight: 600; cursor: pointer; }
.op { background: #2d1b69; color: #c084fc; }
.fn { background: #1e293b; color: #94a3b8; }
.eq { background: linear-gradient(135deg, #8b5cf6, #22d3ee); color: #060811; font-weight: 800; }
.zero { grid-column: span 2; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """const display = document.getElementById('display');
let expr = '';
function safeEval(input) {
  if (!/^[0-9+\-*/().\s]+$/.test(input)) return 'Error';
  try { return String(Function('"use strict";return (' + input + ')')()); }
  catch { return 'Error'; }
}
document.querySelectorAll('button').forEach(btn => {
  btn.addEventListener('click', () => {
    const k = btn.dataset.k;
    if (k === 'C') expr = '';
    else if (k === '=') expr = safeEval(expr);
    else expr += k;
    display.textContent = expr || '0';
  });
});"""
                ),
            )
        ),
        StarterTemplate(
            id = "tpl_todo",
            type = ProjectTemplateType.TODO,
            name = "Smart Task Board",
            description = "Interactive task list with add, complete, filter, and delete actions.",
            category = "Productivity",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Task Board</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="app">
    <h1>Tasks</h1>
    <form id="form">
      <input id="input" placeholder="Add a new task..." />
      <button type="submit">Add</button>
    </form>
    <ul id="list"></ul>
  </div>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """body { margin: 0; font-family: system-ui, sans-serif; background: #070a14; color: #f1f5f9; padding: 20px; }
.app { max-width: 480px; margin: 0 auto; }
h1 { color: #22d3ee; margin-bottom: 16px; }
form { display: flex; gap: 8px; margin-bottom: 18px; }
input { flex: 1; padding: 12px; border-radius: 12px; border: 1px solid #263458; background: #101626; color: #fff; }
button { padding: 12px 18px; border-radius: 12px; border: none; background: #8b5cf6; color: #fff; font-weight: 700; cursor: pointer; }
ul { list-style: none; padding: 0; display: grid; gap: 10px; }
li { display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #101626; border: 1px solid #223052; border-radius: 12px; }
li.done span { text-decoration: line-through; color: #64748b; }
li button { background: #3b111c; color: #fda4af; padding: 6px 10px; font-size: 0.8rem; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """const tasks = [
  { text: 'Design hero banner', done: false },
  { text: 'Connect Render backend', done: true }
];
const list = document.getElementById('list');
function render() {
  list.innerHTML = '';
  tasks.forEach((t, i) => {
    const li = document.createElement('li');
    if (t.done) li.className = 'done';
    const span = document.createElement('span');
    span.textContent = t.text;
    span.onclick = () => { tasks[i].done = !tasks[i].done; render(); };
    const del = document.createElement('button');
    del.textContent = 'Delete';
    del.onclick = () => { tasks.splice(i, 1); render(); };
    li.append(span, del);
    list.append(li);
  });
}
document.getElementById('form').onsubmit = e => {
  e.preventDefault();
  const v = document.getElementById('input').value.trim();
  if (!v) return;
  tasks.unshift({ text: v, done: false });
  document.getElementById('input').value = '';
  render();
};
render();"""
                ),
            )
        ),
        StarterTemplate(
            id = "tpl_dashboard",
            type = ProjectTemplateType.DASHBOARD,
            name = "Analytics Pulse",
            description = "Compact mobile metrics dashboard with live bar visualization and refresh button.",
            category = "Dashboard",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Analytics Pulse</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="wrap">
    <div class="top">
      <h1>Pulse Metrics</h1>
      <button id="refresh">Refresh</button>
    </div>
    <div class="kpis">
      <div class="kpi"><span>Users</span><strong id="k1">2,840</strong></div>
      <div class="kpi"><span>Latency</span><strong id="k2">118ms</strong></div>
    </div>
    <div class="chart-card">
      <h3>Weekly Requests</h3>
      <div id="bars" class="bars"></div>
    </div>
  </div>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """body { margin: 0; font-family: system-ui, sans-serif; background: #060914; color: #f8fafc; padding: 20px; }
.top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; }
h1 { font-size: 1.4rem; margin: 0; }
button { background: #22d3ee; color: #060811; border: none; padding: 8px 14px; border-radius: 10px; font-weight: 700; cursor: pointer; }
.kpis { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 18px; }
.kpi, .chart-card { background: #101626; border: 1px solid #223052; border-radius: 16px; padding: 16px; }
.kpi span { color: #94a3b8; font-size: 0.85rem; }
.kpi strong { display: block; font-size: 1.5rem; margin-top: 4px; color: #a78bfa; }
.bars { display: flex; align-items: flex-end; gap: 10px; height: 140px; padding-top: 12px; }
.bar-wrap { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px; height: 100%; justify-content: flex-end; }
.bar { width: 100%; border-radius: 8px 8px 4px 4px; background: linear-gradient(180deg, #22d3ee, #8b5cf6); transition: height 0.3s ease; }
.bar-wrap small { color: #64748b; font-size: 0.7rem; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """const days = ['M','T','W','T','F','S','S'];
function render() {
  const vals = days.map(() => Math.floor(30 + Math.random() * 70));
  document.getElementById('k1').textContent = (2100 + Math.floor(Math.random() * 900)).toLocaleString();
  document.getElementById('k2').textContent = (85 + Math.floor(Math.random() * 65)) + 'ms';
  document.getElementById('bars').innerHTML = vals.map((v, i) =>
    `<div class="bar-wrap"><div class="bar" style="height:${'$'}{v}%"></div><small>${'$'}{days[i]}</small></div>`
  ).join('');
}
document.getElementById('refresh').addEventListener('click', render);
render();"""
                ),
            )
        ),
        StarterTemplate(
            id = "tpl_game",
            type = ProjectTemplateType.GAME,
            name = "Star Catcher Game",
            description = "Playable HTML5 Canvas touch game with score and instant restart.",
            category = "Game",
            entryFile = "index.html",
            files = listOf(
                Triple(
                    "index.html",
                    "html",
                    """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Star Catcher</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="hud">
    <span>Score: <strong id="score">0</strong></span>
    <button id="restart">Restart</button>
  </div>
  <canvas id="c"></canvas>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                Triple(
                    "style.css",
                    "css",
                    """body { margin: 0; background: #060811; color: #f8fafc; font-family: system-ui, sans-serif; display: flex; flex-direction: column; height: 100vh; }
.hud { display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; background: #101626; border-bottom: 1px solid #223052; }
button { background: #8b5cf6; color: #fff; border: none; padding: 8px 14px; border-radius: 10px; font-weight: 700; }
canvas { flex: 1; width: 100%; touch-action: none; }"""
                ),
                Triple(
                    "app.js",
                    "javascript",
                    """const canvas = document.getElementById('c');
const ctx = canvas.getContext('2d');
let score = 0, stars = [], W = 320, H = 480;
function resize() { W = canvas.width = canvas.clientWidth; H = canvas.height = canvas.clientHeight; }
window.addEventListener('resize', resize); resize();
function spawn() { stars.push({ x: 24 + Math.random() * (W - 48), y: 24 + Math.random() * (H - 48), r: 18, t: 0 }); }
canvas.addEventListener('pointerdown', e => {
  const rect = canvas.getBoundingClientRect();
  const x = e.clientX - rect.left, y = e.clientY - rect.top;
  stars = stars.filter(s => {
    const hit = Math.hypot(s.x - x, s.y - y) <= s.r + 16;
    if (hit) { score += 10; document.getElementById('score').textContent = score; spawn(); }
    return !hit;
  });
});
document.getElementById('restart').onclick = () => { score = 0; document.getElementById('score').textContent = 0; stars = []; spawn(); spawn(); };
spawn(); spawn();
function loop() {
  ctx.fillStyle = '#060811'; ctx.fillRect(0, 0, W, H);
  stars.forEach(s => {
    s.t += 0.08;
    const pulse = s.r + Math.sin(s.t) * 3;
    ctx.beginPath(); ctx.arc(s.x, s.y, pulse, 0, Math.PI * 2);
    ctx.fillStyle = '#22d3ee'; ctx.fill();
    ctx.strokeStyle = '#8b5cf6'; ctx.lineWidth = 3; ctx.stroke();
  });
  requestAnimationFrame(loop);
}
loop();"""
                ),
            )
        ),
    )

    fun blankFiles(projectName: String): List<Triple<String, String, String>> = listOf(
        Triple(
            "index.html",
            "html",
            """<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$projectName</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <main class="container">
    <h1>$projectName</h1>
    <p>Edit index.html, style.css, and app.js in MYRAA Code Studio.</p>
    <button id="btn">Tap me</button>
  </main>
  <script src="app.js"></script>
</body>
</html>"""
        ),
        Triple(
            "style.css",
            "css",
            """body {
  margin: 0;
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: #070a14;
  color: #f1f5f9;
  font-family: system-ui, sans-serif;
}
.container { text-align: center; padding: 24px; }
button {
  margin-top: 12px;
  background: linear-gradient(135deg, #8b5cf6, #22d3ee);
  color: #060811;
  border: none;
  padding: 12px 20px;
  border-radius: 12px;
  font-weight: 700;
}"""
        ),
        Triple(
            "app.js",
            "javascript",
            """document.getElementById('btn').addEventListener('click', () => {
  console.log('Hello from MYRAA Code Studio!');
  alert('Hello from $projectName!');
});"""
        ),
        Triple(
            "README.md",
            "markdown",
            "# $projectName\n\nCreated with MYRAA Code Studio.\n"
        ),
    )
}
