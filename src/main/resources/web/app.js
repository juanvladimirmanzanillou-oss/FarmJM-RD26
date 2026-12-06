'use strict';
/* FarmJM Web: interfaz de una página. Todo el texto dinámico pasa por esc() para evitar XSS. */
const $ = (s, e = document) => e.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const dinero = n => 'RD$ ' + Number(n || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const COLORES = ['#0F766E', '#14B8A6', '#B45309', '#14233A', '#047857', '#B91C1C'];
let token = sessionStorage.getItem('fjm_token');
let yo = null;
let actual = null;
let appClockTimer = null;
let mediaTemaSistema = null;
let listenerTemaSistema = null;

function preferenciaTema() {
  try {
    const guardada = localStorage.getItem('farmjm_theme');
    return ['light', 'dark'].includes(guardada) ? guardada : 'system';
  } catch (e) { return 'system'; }
}

function temaDelSistema() {
  return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

function aplicarTema(preferencia = preferenciaTema()) {
  const shell = $('#app .app-shell');
  if (!shell) return;
  const tema = preferencia === 'system' ? temaDelSistema() : preferencia;
  shell.dataset.theme = tema;
  shell.dataset.themePreference = preferencia;
  const boton = $('#theme-toggle');
  if (boton) {
    boton.title = preferencia === 'system' ? `Tema automático del sistema (${tema === 'dark' ? 'oscuro' : 'claro'})` : `Tema ${tema === 'dark' ? 'oscuro' : 'claro'}`;
    boton.setAttribute('aria-label', boton.title + '. Abrir opciones de tema');
  }
  document.querySelectorAll('[data-theme-choice]').forEach(opcion => {
    const activa = opcion.dataset.themeChoice === preferencia;
    opcion.classList.toggle('selected', activa);
    opcion.setAttribute('aria-checked', String(activa));
  });
}

// ---------------------------------------------------------------- API
async function api(ruta, { metodo, cuerpo, blob } = {}) {
  const r = await fetch('/api' + ruta, {
    method: metodo || (cuerpo !== undefined ? 'POST' : 'GET'),
    headers: { ...(token ? { Authorization: 'Bearer ' + token } : {}), ...(cuerpo !== undefined ? { 'Content-Type': 'application/json' } : {}) },
    body: cuerpo !== undefined ? JSON.stringify(cuerpo) : undefined
  });
  if (r.ok && blob) return r.blob();
  let d = {};
  try { d = await r.json(); } catch (e) { /* sin cuerpo */ }
  if (!r.ok) {
    if (d.sesion) { cerrarLocal(); }
    const err = new Error(d.error || 'Error de conexión con el servidor.');
    err.volver = d.volver;
    throw err;
  }
  return d;
}
const puede = (mod, acc) => !!(yo && yo.permisos[mod] && yo.permisos[mod].includes(acc));

// ---------------------------------------------------------------- acceso (login + 2FA)
function vistaLogin(aviso) {
  if (appClockTimer) { window.clearInterval(appClockTimer); appClockTimer = null; }
  document.onkeydown = null;
  document.onpointerdown = null;
  $('#app').innerHTML = `<div class="login"><form class="card-login" id="f">
    <img class="logo-full" src="/brand-login-farmjm.svg" alt="FarmJM — Tu salud, siempre cerca"><p class="muted">Sistema Integral de Farmacia · versión web</p>
    <label for="u">USUARIO</label><input id="u" autocomplete="username" required>
    <label for="c">CONTRASEÑA</label><input id="c" type="password" autocomplete="current-password" required>
    <p class="err" id="e" role="alert">${esc(aviso || '')}</p>
    <button class="btn p" style="width:100%">Iniciar sesión</button>
    <p class="muted">Acceso protegido con verificación en dos pasos (2FA).</p>
    <div class="login-extras"><button class="btn" type="button" id="demo">Explorar demostración</button>
      <div class="login-qr"><img src="/qr-web.png" alt="Código QR para abrir FarmJM en el celular"><span>Escanea para abrir FarmJM desde tu celular</span></div>
    </div></form></div>`;
  $('#demo').onclick = vistaDemo;
  $('#f').onsubmit = async ev => {
    ev.preventDefault();
    const b = $('#f button'); b.disabled = true; $('#e').textContent = '';
    try { vistaDosFactores(await api('/login', { cuerpo: { usuario: $('#u').value, clave: $('#c').value } })); }
    catch (e) { $('#e').textContent = e.message; $('#c').value = ''; b.disabled = false; }
  };
  $('#u').focus();
}

// La demostración es un recorrido local, de solo lectura y con datos inventados.
const DEMO_VISTAS = [
  { id: 'DASHBOARD', titulo: 'Inicio · Dashboard', icono: '🏠', descripcion: 'Resumen de actividad y alertas de ejemplo.', kpis: [['Ventas del mes', 'RD$ 84,250.00'], ['Facturas de hoy', '18'], ['Medicamentos activos', '126'], ['Alertas de inventario', '7']], columnas: ['Indicador', 'Estado'], filas: [['Caja de demostración', 'Abierta · RD$ 5,000.00'], ['Lotes próximos a vencer', '3 productos'], ['Actividad reciente', 'Datos ficticios']] },
  { id: 'POS', titulo: 'Facturación · Punto de venta', icono: '🛒', descripcion: 'Carrito, descuentos, comprobantes y métodos de pago.', kpis: [['Productos de muestra', '4'], ['Subtotal', 'RD$ 1,250.00'], ['ITBIS de muestra', 'RD$ 0.00'], ['Total', 'RD$ 1,250.00']], columnas: ['Producto', 'Cantidad', 'Precio'], filas: [['Acetaminofén 500 mg', '2', 'RD$ 250.00'], ['Vitamina C 1 g', '1', 'RD$ 450.00'], ['Suero oral', '2', 'RD$ 150.00']] },
  { id: 'INVENTARIO', titulo: 'Inventario y lotes', icono: '📦', descripcion: 'Catálogo, existencias, trazabilidad y alertas FEFO.', kpis: [['En catálogo', '126'], ['Stock bajo', '7'], ['Vencimiento ≤ 90 días', '3'], ['Lotes activos', '214']], columnas: ['Código', 'Medicamento', 'Lote', 'Existencia', 'Vence'], filas: [['DEMO-001', 'Acetaminofén 500 mg', 'L-DEMO-25', '42', '2027-08-30'], ['DEMO-002', 'Vitamina C 1 g', 'L-DEMO-18', '8', '2027-03-15'], ['DEMO-003', 'Suero oral', 'L-DEMO-11', '25', '2028-01-20']] },
  { id: 'COMPRAS', titulo: 'Compras y proveedores', icono: '🧾', descripcion: 'Recepción de compras y consulta de proveedores.', kpis: [['Órdenes del mes', '12'], ['Pendientes', '2'], ['Proveedores', '9'], ['Compras de muestra', 'RD$ 38,400.00']], columnas: ['Orden', 'Proveedor', 'Fecha', 'Estado'], filas: [['OC-DEMO-102', 'Distribuidora Ejemplo', '2026-12-02', 'Recibida'], ['OC-DEMO-103', 'Farma Muestra', '2026-12-04', 'Pendiente']] },
  { id: 'CLIENTES', titulo: 'Clientes', icono: '👥', descripcion: 'Directorio e historial con información ficticia.', kpis: [['Registrados', '243'], ['Frecuentes', '38'], ['Nuevos este mes', '16'], ['Aviso', 'Datos ficticios']], columnas: ['Código', 'Cliente de ejemplo', 'Tipo', 'Estado'], filas: [['CLI-DEMO-01', 'Cliente de muestra A', 'Regular', 'Activo'], ['CLI-DEMO-02', 'Cliente de muestra B', 'Frecuente', 'Activo']] },
  { id: 'CAJA', titulo: 'Caja · Apertura y arqueo', icono: '🏦', descripcion: 'Fondo inicial, movimientos, arqueo y cierre de turno.', kpis: [['Turno', 'DEMO-3001'], ['Fondo inicial', 'RD$ 5,000.00'], ['Efectivo esperado', 'RD$ 8,450.00'], ['Estado', 'Solo demostración']], columnas: ['Movimiento', 'Método', 'Monto'], filas: [['Venta DEMO-001', 'Efectivo', 'RD$ 1,250.00'], ['Venta DEMO-002', 'Tarjeta', 'RD$ 980.00'], ['Retiro de ejemplo', 'Efectivo', 'RD$ 300.00']] },
  { id: 'RECETAS', titulo: 'Recetas y controlados', icono: '📄', descripcion: 'Registro demostrativo de recetas y control especial.', kpis: [['Recetas del mes', '32'], ['Pendientes', '2'], ['Controlados', '4'], ['Acceso', 'Solo lectura']], columnas: ['Referencia', 'Medicamento', 'Fecha', 'Estado'], filas: [['RX-DEMO-01', 'Producto de muestra A', '2026-12-01', 'Verificada'], ['RX-DEMO-02', 'Producto de muestra B', '2026-12-04', 'Pendiente']] },
  { id: 'DEVOLUCIONES', titulo: 'Devoluciones y notas de crédito', icono: '↩', descripcion: 'Consulta de devoluciones asociadas a facturas.', kpis: [['Devoluciones de muestra', '3'], ['Notas de crédito', '3'], ['Monto referencial', 'RD$ 1,100.00'], ['Acciones', 'Deshabilitadas']], columnas: ['Referencia', 'Factura', 'Motivo', 'Monto'], filas: [['NC-DEMO-01', 'F-DEMO-201', 'Producto de ejemplo', 'RD$ 250.00'], ['NC-DEMO-02', 'F-DEMO-198', 'Cambio de muestra', 'RD$ 400.00']] },
  { id: 'REPORTES', titulo: 'Reportes', icono: '📊', descripcion: 'Ejemplos de informes de ventas e inventario.', kpis: [['Ventas últimos 7 días', 'RD$ 24,850.00'], ['Unidades', '92'], ['Reporte', 'PDF / CSV'], ['Filtro', 'Fechas']], columnas: ['Día de ejemplo', 'Ventas', 'Facturas'], filas: [['Lunes', 'RD$ 3,250.00', '8'], ['Martes', 'RD$ 4,100.00', '11'], ['Miércoles', 'RD$ 2,900.00', '7']] },
  { id: 'USUARIOS', titulo: 'Usuarios y roles', icono: '🔑', descripcion: 'Perfiles ilustrativos; no son cuentas de acceso.', kpis: [['Roles', '7'], ['Cuentas ficticias', '5'], ['2FA', 'Disponible'], ['Edición', 'Deshabilitada']], columnas: ['Usuario de muestra', 'Rol', 'Acceso'], filas: [['usuario.demo1', 'Supervisor', 'Vista ilustrativa'], ['usuario.demo2', 'Farmacéutico', 'Vista ilustrativa'], ['usuario.demo3', 'Auditor', 'Vista ilustrativa']] },
  { id: 'AUDITORIA', titulo: 'Auditoría y bitácora', icono: '🛡️', descripcion: 'Ejemplos de eventos para mostrar trazabilidad.', kpis: [['Eventos de ejemplo', '24'], ['Accesos fallidos', '0'], ['Período', 'Últimas 24 h'], ['Datos', 'Ficticios']], columnas: ['Hora', 'Evento de ejemplo', 'Resultado'], filas: [['09:15', 'Apertura de caja DEMO', 'Correcto'], ['10:42', 'Consulta de inventario DEMO', 'Correcto'], ['11:05', 'Generación de reporte DEMO', 'Correcto']] }
];

function vistaDemo() {
  if (appClockTimer) { window.clearInterval(appClockTimer); appClockTimer = null; }
  document.onkeydown = null;
  document.onpointerdown = null;
  token = null; yo = null; sessionStorage.removeItem('fjm_token');
  $('#app').innerHTML = `<div class="shell demo-shell"><header class="top"><span class="t">FarmJM · Recorrido de demostración</span><span class="sp"></span><span class="chip">Solo lectura</span><button class="btn" id="demo-salir">Volver al acceso</button></header>
    <nav class="side" aria-label="Módulos de demostración"><div class="marca"><img class="marca-img" src="/brand-home-farmjm.svg" alt="FarmJM — Tu salud, siempre cerca"></div>
    ${DEMO_VISTAS.map(m => `<button class="nav demo-nav" data-demo="${esc(m.id)}"><span class="ico">${m.icono}</span><span class="tx">${esc(m.titulo)}</span></button>`).join('')}
    <div class="pie"><b>Acceso visitante</b>Datos de muestra</div></nav><main id="demo-main"></main></div>`;
  $('#demo-salir').onclick = () => vistaLogin();
  document.querySelectorAll('.demo-nav').forEach(b => b.onclick = () => renderDemo(b.dataset.demo));
  renderDemo('DASHBOARD');
}

function renderDemo(id) {
  const m = DEMO_VISTAS.find(x => x.id === id) || DEMO_VISTAS[0];
  document.querySelectorAll('.demo-nav').forEach(b => b.classList.toggle('on', b.dataset.demo === m.id));
  $('#demo-main').innerHTML = `<div class="demo-banner"><b>Demostración de solo lectura</b><span>Todos los registros son ficticios. Las operaciones y los cambios están deshabilitados.</span></div>
    <h1>${m.icono} ${esc(m.titulo)}</h1><p class="muted">${esc(m.descripcion)}</p>
    <section class="grid k4 demo-kpis">${m.kpis.map(k => `<article class="kpi"><small>${esc(k[0])}</small><b>${esc(k[1])}</b></article>`).join('')}</section>
    <section class="panel demo-panel"><h2>Vista de ejemplo</h2><div class="tabla demo-table"><table><thead><tr>${m.columnas.map(c => `<th>${esc(c)}</th>`).join('')}</tr></thead>
    <tbody>${m.filas.map(f => `<tr>${f.map(c => `<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</tbody></table></div></section>
    <p class="muted demo-note">En la aplicación completa, este módulo incluye las herramientas operativas disponibles según el rol.</p>`;
}

function vistaDosFactores(r) {
  const qr = r.activar ? `<p>1. Instale Google Authenticator o Microsoft Authenticator.</p><p>2. Escanee este código QR (o escriba la clave).</p>
    <img src="${esc(r.qr)}" alt="Código QR para el 2FA"><label>CLAVE MANUAL</label><div class="secret">${esc(r.secreto.replace(/(.{4})/g, '$1 ').trim())}</div>
    <p>3. Escriba el código de 6 dígitos que muestra la aplicación.</p>` : '<p>Escriba el código de 6 dígitos de su aplicación Authenticator.</p>';
  $('#app').innerHTML = `<div class="login"><form class="card-login" id="f"><h1>${r.activar ? 'Active la verificación en dos pasos' : 'Verificación en dos pasos'}</h1>
    ${qr}<label for="k">CÓDIGO</label><input id="k" class="codigo" inputmode="numeric" maxlength="6" pattern="\\d{6}" autocomplete="one-time-code" placeholder="000000" required>
    <p class="err" id="e" role="alert"></p><button class="btn p" style="width:100%">Verificar</button>
    <p class="muted">Máximo 3 intentos; luego la cuenta se bloquea 5 minutos.</p><button type="button" class="link" id="v">Volver al inicio de sesión</button></form></div>`;
  $('#v').onclick = () => vistaLogin();
  $('#k').oninput = e => { e.target.value = e.target.value.replace(/\D/g, ''); };
  $('#f').onsubmit = async ev => {
    ev.preventDefault();
    const b = $('#f button'); b.disabled = true; $('#e').textContent = '';
    try {
      const d = await api('/2fa', { cuerpo: { pendiente: r.pendiente, codigo: $('#k').value } });
      token = d.token; sessionStorage.setItem('fjm_token', token); yo = d; vistaApp();
    } catch (e) {
      if (e.volver) return vistaLogin(e.message);
      $('#e').textContent = e.message; $('#k').value = ''; b.disabled = false;
    }
  };
  $('#k').focus();
}

function cerrarLocal() { token = null; yo = null; sessionStorage.removeItem('fjm_token'); vistaLogin('Su sesión terminó. Inicie sesión de nuevo.'); }
async function salir() { try { await api('/salir', { cuerpo: {} }); } catch (e) { /* ya expiró */ } token = null; yo = null; sessionStorage.removeItem('fjm_token'); vistaLogin(); }

// ---------------------------------------------------------------- estructura
const MODULOS = [
  ['DASHBOARD', 'Dashboard', '🏠', vistaDashboard], ['POS', 'Punto de Venta', '🛒', vistaPos], ['INVENTARIO', 'Inventario & Lotes', '📦', vistaInventario],
  ['COMPRAS', 'Compras y proveedores', '🧾', vistaCompras], ['CLIENTES', 'Clientes', '👥', vistaClientes], ['CAJA', 'Caja', '🏛', vistaCaja], ['REPORTES', 'Reportes', '📊', vistaReportes],
  ['USUARIOS', 'Usuarios y Roles', '🔑', vistaUsuarios], ['AUDITORIA', 'Auditoría & Logs', '🛡', vistaAuditoria]
];
const GRUPOS_NAV = [
  { nombre: 'Inicio', directo: 'DASHBOARD' },
  { nombre: 'Inventario', modulos: ['INVENTARIO'] },
  { nombre: 'Compras', modulos: ['COMPRAS'] },
  { nombre: 'Facturación', modulos: ['POS'] },
  { nombre: 'Operaciones', modulos: ['CLIENTES', 'CAJA'] },
  { nombre: 'Reportes', modulos: ['REPORTES'] },
  { nombre: 'Administración', modulos: ['USUARIOS', 'AUDITORIA'] }
];

function vistaApp() {
  const lista = MODULOS.filter(m => puede(m[0], 'VER'));
  const nav = GRUPOS_NAV.map(g => {
    if (g.directo) {
      const m = lista.find(x => x[0] === g.directo);
      return m ? `<button class="nav nav-home" data-m="${m[0]}" title="Inicio"><span class="ico">${m[2]}</span><span class="tx">Inicio</span></button>` : '';
    }
    const items = (g.modulos || []).map(id => lista.find(m => m[0] === id)).filter(Boolean);
    if (!items.length) return '';
    return `<div class="nav-dropdown"><button class="nav-group" type="button" aria-expanded="false"><span>${esc(g.nombre)}</span><span class="nav-chevron">⌄</span></button>
      <div class="nav-menu" hidden>${items.map(m => `<button class="nav nav-sub" data-m="${m[0]}" type="button"><span class="ico">${m[2]}</span><span class="tx">${esc(m[1])}</span></button>`).join('')}</div></div>`;
  }).join('');
  const atajos = [['POS', 'F2', 'Facturar'], ['CAJA', 'F4', 'Arqueo'], ['INVENTARIO', 'F8', 'Inventario']]
    .filter(([id]) => lista.some(m => m[0] === id));
  $('#app').innerHTML = `<div class="shell app-shell"><header class="top">
    <button class="menu-toggle" id="nav-toggle" type="button" aria-label="Contraer menú" title="Contraer menú">☰</button>
    <span class="t" id="tit">Dashboard</span><span class="top-dot">•</span><time class="top-time" id="clock"></time><span class="sp"></span>
    <span class="db-status checking" id="db-status"><i></i> Verificando MySQL</span><span class="chip">${esc(yo.rol)}</span>
    <div class="theme-control"><button class="theme-toggle" id="theme-toggle" type="button" aria-haspopup="menu" aria-expanded="false" title="Opciones de tema"><span class="theme-sun" aria-hidden="true">☀</span><span class="theme-moon" aria-hidden="true">☾</span></button>
      <div class="theme-menu" id="theme-menu" role="menu" hidden>
        <button type="button" role="menuitemradio" data-theme-choice="system">Automático del sistema</button>
        <button type="button" role="menuitemradio" data-theme-choice="light">☀　Modo claro</button>
        <button type="button" role="menuitemradio" data-theme-choice="dark">☾　Modo oscuro</button>
      </div></div>
    <div class="dash-shortcuts">${atajos.map(([id, tecla, nombre]) => `<button class="shortcut" type="button" data-go="${id}"><kbd>${tecla}</kbd> ${nombre}</button>`).join('')}</div>
  </header>
  <nav class="module-nav" aria-label="Módulos principales">${nav}</nav>
  <aside class="side" aria-label="Perfil y estado de caja">
    <div class="marca"><img class="marca-img" src="/brand-home-farmjm.svg" alt="FarmJM — Tu salud, siempre cerca"></div>
    <button class="side-caja" id="caja-resumen" type="button" data-go="CAJA" aria-label="Ver estado de caja">
      <span class="caja-dot"></span><span><b>Caja</b><small>Cargando estado…</small></span><strong>···</strong>
    </button>
    <div class="pie"><span class="avatar">${esc((yo.nombre || '?').split(/\s+/).map(p => p[0]).slice(0, 2).join('').toUpperCase())}</span><span><b>${esc(yo.nombre)}</b><small>${esc(yo.rol)}</small></span></div>
    <button class="salir" id="s" title="Cerrar sesión">⎋ <span class="tx">Cerrar sesión</span></button>
    <small class="side-foot">Farmacia JM v2.0 · Sistema integral</small>
  </aside>
  <main id="main"></main></div>`;
  document.querySelectorAll('.nav[data-m]').forEach(b => b.onclick = () => ir(b.dataset.m));
  document.querySelectorAll('.nav-group').forEach(b => b.onclick = () => {
    const menu = b.nextElementSibling;
    const abrir = menu.hidden;
    document.querySelectorAll('.nav-menu').forEach(x => { x.hidden = true; x.previousElementSibling.setAttribute('aria-expanded', 'false'); });
    menu.hidden = !abrir;
    b.setAttribute('aria-expanded', String(abrir));
    if (abrir) {
      const rect = b.getBoundingClientRect();
      const ancho = menu.offsetWidth || 220;
      const alto = menu.offsetHeight || 120;
      const left = Math.max(8, Math.min(rect.left, window.innerWidth - ancho - 8));
      const below = rect.bottom + 4;
      const top = below + alto <= window.innerHeight - 8 ? below : Math.max(8, rect.top - alto - 4);
      menu.style.left = left + 'px';
      menu.style.top = top + 'px';
    }
  });
  const selectorTema = $('#theme-toggle');
  const menuTema = $('#theme-menu');
  selectorTema.onclick = () => {
    const abrir = menuTema.hidden;
    document.querySelectorAll('.nav-menu').forEach(x => { x.hidden = true; x.previousElementSibling.setAttribute('aria-expanded', 'false'); });
    menuTema.hidden = !abrir;
    selectorTema.setAttribute('aria-expanded', String(abrir));
    if (abrir) {
      const rect = selectorTema.getBoundingClientRect();
      const ancho = menuTema.offsetWidth || 210;
      const alto = menuTema.offsetHeight || 130;
      menuTema.style.left = Math.max(8, Math.min(rect.right - ancho, window.innerWidth - ancho - 8)) + 'px';
      menuTema.style.top = rect.bottom + alto <= window.innerHeight - 8 ? rect.bottom + 4 + 'px' : Math.max(8, rect.top - alto - 4) + 'px';
    }
  };
  document.querySelectorAll('[data-theme-choice]').forEach(b => b.onclick = () => {
    const opcion = b.dataset.themeChoice;
    try { localStorage.setItem('farmjm_theme', opcion); } catch (e) { /* mantener tema en esta sesión */ }
    aplicarTema(opcion);
    menuTema.hidden = true;
    selectorTema.setAttribute('aria-expanded', 'false');
  });
  if (mediaTemaSistema && listenerTemaSistema) {
    if (mediaTemaSistema.removeEventListener) mediaTemaSistema.removeEventListener('change', listenerTemaSistema);
    else if (mediaTemaSistema.removeListener) mediaTemaSistema.removeListener(listenerTemaSistema);
  }
  mediaTemaSistema = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
  listenerTemaSistema = () => { if (preferenciaTema() === 'system') aplicarTema('system'); };
  if (mediaTemaSistema && mediaTemaSistema.addEventListener) mediaTemaSistema.addEventListener('change', listenerTemaSistema);
  else if (mediaTemaSistema && mediaTemaSistema.addListener) mediaTemaSistema.addListener(listenerTemaSistema);
  aplicarTema(preferenciaTema());
  document.querySelectorAll('[data-go]').forEach(b => b.onclick = () => ir(b.dataset.go));
  document.querySelectorAll('.shortcut').forEach(b => b.onclick = () => ir(b.dataset.go));
  $('#nav-toggle').onclick = () => {
    const collapsed = $('#app .app-shell').classList.toggle('sidebar-collapsed');
    $('#nav-toggle').setAttribute('aria-label', collapsed ? 'Expandir menú' : 'Contraer menú');
  };
  const actualizarHora = () => { const c = $('#clock'); if (c) c.textContent = new Date().toLocaleString('es-DO', { dateStyle: 'short', timeStyle: 'short' }); };
  actualizarHora();
  if (appClockTimer) window.clearInterval(appClockTimer);
  appClockTimer = window.setInterval(actualizarHora, 60000);
  document.onkeydown = ev => {
    if (ev.key === 'Escape') {
      document.querySelectorAll('.nav-menu').forEach(x => { x.hidden = true; x.previousElementSibling.setAttribute('aria-expanded', 'false'); });
      $('#theme-menu').hidden = true;
      $('#theme-toggle').setAttribute('aria-expanded', 'false');
      return;
    }
    if (ev.target && ev.target.matches('input, textarea, select, [contenteditable="true"]')) return;
    const destino = { F2: 'POS', F4: 'CAJA', F8: 'INVENTARIO' }[ev.key];
    if (destino && lista.some(m => m[0] === destino)) { ev.preventDefault(); ir(destino); }
  };
  document.onpointerdown = ev => {
    if (ev.target instanceof Element && !ev.target.closest('.nav-dropdown')) {
      document.querySelectorAll('.nav-menu').forEach(x => { x.hidden = true; x.previousElementSibling.setAttribute('aria-expanded', 'false'); });
    }
    if (ev.target instanceof Element && !ev.target.closest('.theme-control')) {
      $('#theme-menu').hidden = true;
      $('#theme-toggle').setAttribute('aria-expanded', 'false');
    }
  };
  $('#s').onclick = salir;
  api('/caja').then(c => {
    const db = $('#db-status');
    if (db) { db.classList.remove('checking'); db.innerHTML = '<i></i> MySQL conectado'; }
    const caja = $('#caja-resumen');
    if (!caja) return;
    caja.classList.toggle('abierta', !!c.abierta);
    caja.classList.toggle('cerrada', !c.abierta);
    caja.innerHTML = `<span class="caja-dot"></span><span><b>Caja ${c.abierta ? 'abierta' : 'cerrada'}</b><small>Monto base: ${dinero(c.base)}</small></span><strong>${c.id ? '#' + String(c.id).padStart(3, '0') : '#000'}</strong>`;
  }).catch(() => {
    const db = $('#db-status');
    if (db) { db.classList.remove('checking'); db.classList.add('offline'); db.innerHTML = '<i></i> Sin conexión'; }
    const caja = $('#caja-resumen');
    if (caja) caja.innerHTML = '<span class="caja-dot"></span><span><b>Estado de caja</b><small>Consultar en Arqueo</small></span><strong>›</strong>';
  });
  ir(lista[0][0]);
}

async function ir(id) {
  const m = MODULOS.find(x => x[0] === id);
  actual = id;
  document.querySelectorAll('.nav[data-m]').forEach(b => b.classList.toggle('on', b.dataset.m === id));
  document.querySelectorAll('.nav-dropdown').forEach(g => {
    const activa = !!g.querySelector(`.nav[data-m="${id}"]`);
    g.classList.toggle('group-active', activa);
    g.querySelector('.nav-menu').hidden = true;
    g.querySelector('.nav-group').setAttribute('aria-expanded', 'false');
  });
  $('#tit').textContent = id === 'DASHBOARD' ? 'Dashboard' : m[1];
  $('#main').innerHTML = '<p class="muted">Cargando...</p>';
  try { await m[3]($('#main')); } catch (e) { $('#main').innerHTML = `<p class="err">${esc(e.message)}</p>`; }
}

// ---------------------------------------------------------------- utilidades de UI
function modal(titulo, html, guardar) {
  const d = $('#modal');
  d.innerHTML = `<form method="dialog" id="mf"><h1>${esc(titulo)}</h1>${html}<p class="err" id="me" role="alert"></p>
    <div class="fila" style="justify-content:flex-end"><button type="button" class="btn" id="mc">Cancelar</button><button class="btn p" id="mg">Guardar</button></div></form>`;
  $('#mc').onclick = () => d.close();
  $('#mf').onsubmit = async ev => {
    ev.preventDefault();
    $('#mg').disabled = true; $('#me').textContent = '';
    try { await guardar(); d.close(); } catch (e) { $('#me').textContent = e.message; $('#mg').disabled = false; }
  };
  d.showModal();
}
const campo = (id, et, v = '', tipo = 'text', extra = '') => `<label for="${id}">${et}</label><input id="${id}" type="${tipo}" value="${esc(v)}" ${extra}>`;
const val = id => $('#' + id).value.trim();

/** Tabla con una fila seleccionable. columnas: [titulo, fn(fila), claseOpcional]. */
function tabla(cols, filas, vacio = 'Sin datos') {
  return `<div class="tabla"><table><thead><tr>${cols.map(c => `<th class="${c[2] || ''}">${esc(c[0])}</th>`).join('')}</tr></thead><tbody>${
    filas.length ? filas.map((f, i) => `<tr data-i="${i}">${cols.map(c => `<td class="${c[2] || ''}">${c[1](f)}</td>`).join('')}</tr>`).join('') : `<tr><td colspan="${cols.length}" class="muted">${vacio}</td></tr>`
  }</tbody></table></div>`;
}
function seleccion(cont, filas, alCambiar) {
  cont.querySelectorAll('tbody tr[data-i]').forEach(tr => tr.onclick = () => {
    cont.querySelectorAll('tr.sel').forEach(x => x.classList.remove('sel')); tr.classList.add('sel'); alCambiar(filas[+tr.dataset.i]);
  });
}
const badge = (t, c) => `<span class="badge b-${c}">${esc(t)}</span>`;

// ---------------------------------------------------------------- Dashboard
async function vistaDashboard(el) {
  const d = await api('/dashboard');
  const hora = new Date().getHours();
  const saludo = hora < 12 ? 'Buenos días' : hora < 19 ? 'Buenas tardes' : 'Buenas noches';
  const nombre = (yo.nombre || '').trim().split(/\s+/)[0];
  const icono = t => t.includes('venta') ? '▣' : t.includes('factura') ? '▤' : t.includes('vencer') ? '◷' : t.includes('usuario') ? '♧' : t.includes('acceso') ? '⛨' : t.includes('stock') ? '⚠' : '◈';
  const alertas = d.kpis.filter(k => k.nivel === 'warn' || k.nivel === 'bad');
  const grafico = graficoVentas(d.barras);
  el.innerHTML = `<section class="dashboard-heading"><div><h1>${esc(saludo)}${nombre ? ', ' + esc(nombre) : ''}</h1><p class="muted">${esc(d.subtitulo)}</p></div>
    <button class="refresh-dashboard" id="refresh-dash" type="button" title="Actualizar dashboard" aria-label="Actualizar dashboard">↻</button></section>
    <section class="dashboard-section-head"><h2>Resumen</h2><p class="muted">Indicadores del sistema</p></section>
    <section class="grid k4 dashboard-kpis">${d.kpis.map(k => `<article class="dashboard-kpi ${esc(k.nivel)}"><div><span class="kpi-symbol" aria-hidden="true">${icono(k.etiqueta.toLowerCase())}</span><small>${esc(k.etiqueta)}</small></div><b>${esc(k.valor)}</b></article>`).join('')}</section>
    <section class="dashboard-analytics"><article class="panel dashboard-panel"><h2>${esc(d.tituloBarras)}</h2><p class="muted">Tendencia de los últimos siete días</p>${grafico}</article>
      <article class="panel dashboard-panel"><h2>Alertas y atención</h2><p class="muted">Indicadores que requieren seguimiento</p><div class="dashboard-alerts">${alertas.length ? alertas.map(k => `<div class="dashboard-alert ${k.nivel === 'bad' ? 'bad' : 'warn'}"><span aria-hidden="true">${k.nivel === 'bad' ? '!' : '⚠'}</span><div><b>${esc(k.etiqueta)}</b><small>${esc(k.valor)}</small></div></div>`).join('') : '<div class="dashboard-alert ok"><span aria-hidden="true">✓</span><div><b>Todo en orden</b><small>No hay indicadores que requieran atención</small></div></div>'}</div></article>
    </section>
    <section class="dashboard-activity"><h2>Actividad reciente</h2><p class="muted">Últimos movimientos registrados</p>${tabla([['Fecha y hora', m => esc(m.fecha), 'sec'], ['Usuario', m => esc(m.usuario), 'sec'], ['Módulo', m => esc(m.modulo)], ['Acción', m => esc(m.accion)]], d.movimientos, 'Sin actividad reciente')}</section>`;
  $('#refresh-dash').onclick = () => vistaDashboard(el).catch(e => { el.querySelector('.dashboard-heading p').textContent = e.message; });
}

function graficoVentas(datos) {
  const puntos = Array.isArray(datos) ? datos : [];
  const width = 720, height = 220, left = 56, right = 12, top = 10, bottom = 34;
  const maxValor = Math.max(1, ...puntos.map(p => Number(p.valor) || 0));
  const maxY = Math.ceil(maxValor / 500) * 500 || 500;
  const innerW = width - left - right, innerH = height - top - bottom;
  const posiciones = puntos.map((p, i) => ({
    x: left + (puntos.length < 2 ? innerW / 2 : i * innerW / (puntos.length - 1)),
    y: top + innerH - ((Number(p.valor) || 0) / maxY) * innerH,
    etiqueta: p.etiqueta,
    valor: Number(p.valor) || 0
  }));
  const lineas = Array.from({ length: 5 }, (_, i) => {
    const value = maxY * (4 - i) / 4;
    const y = top + innerH * i / 4;
    return `<line class="chart-grid" x1="${left}" y1="${y}" x2="${width - right}" y2="${y}"/><text class="chart-label" x="${left - 8}" y="${y + 4}" text-anchor="end">${Math.round(value).toLocaleString('en-US')}</text>`;
  }).join('');
  const line = posiciones.map(p => `${p.x},${p.y}`).join(' ');
  const circles = posiciones.map(p => `<circle class="chart-point" cx="${p.x}" cy="${p.y}" r="4"/><text class="chart-label chart-x" x="${p.x}" y="${height - 8}" text-anchor="middle">${esc(p.etiqueta)}</text>`).join('');
  return `<div class="dashboard-chart"><svg viewBox="0 0 ${width} ${height}" role="img" aria-label="Ventas de los últimos siete días">${lineas}<polyline class="chart-line" points="${line}"/>${circles}</svg></div>`;
}

// ---------------------------------------------------------------- Inventario
async function vistaInventario(el) {
  const meds = await api('/medicamentos');
  let sel = null;
  const estado = m => m.dias < 0 ? badge('Vencido', 'bad') : m.dias <= 30 ? badge('Vence en ' + m.dias + ' d', 'bad') : m.dias <= 90 ? badge('Por vencer', 'warn') : m.stock <= 10 ? badge('Stock bajo', 'warn') : badge('Vigente', 'ok');
  el.innerHTML = `<h1>Inventario & Lotes</h1><p class="muted">Existencias por medicamento y lote más próximo a vencer (regla FEFO).</p>
    <div class="fila">${puede('INVENTARIO', 'CREAR') ? '<button class="btn p" id="n">＋ Nuevo medicamento</button>' : ''}${puede('INVENTARIO', 'EDITAR') ? '<button class="btn" id="e" disabled>Editar</button>' : ''}
    ${puede('INVENTARIO', 'ELIMINAR') ? '<button class="btn d" id="x" disabled>Eliminar</button>' : ''}</div><p class="err" id="er"></p>
    <div id="t">${tabla([['Código', m => esc(m.codigo), 'sec'], ['Medicamento', m => esc(m.nombre)], ['Principio activo', m => esc(m.principioActivo), 'sec'], ['Categoría', m => esc(m.categoria), 'sec'],
      ['Precio', m => dinero(m.precio)], ['Stock', m => m.stock], ['Lote', m => esc(m.lote), 'sec'], ['Vence', m => esc(m.vence), 'sec'], ['Estado', estado]], meds)}</div>`;
  const hab = () => { ['e', 'x'].forEach(i => { const b = $('#' + i); if (b) b.disabled = !sel; }); };
  seleccion($('#t'), meds, f => { sel = f; hab(); });
  const form = async m => {
    const cats = await api('/categorias');
    m = m || { id: 0, codigo: '', nombre: '', principioActivo: '', presentacion: '', categoriaId: 0, precio: '', stock: '', requiereReceta: false, controlado: false, idLote: 0, lote: '', vence: '' };
    modal(m.id ? 'Editar medicamento' : 'Nuevo medicamento', campo('f1', 'CÓDIGO DE BARRAS *', m.codigo) + campo('f2', 'NOMBRE COMERCIAL *', m.nombre) + campo('f3', 'PRINCIPIO ACTIVO *', m.principioActivo) +
      campo('f4', 'PRESENTACIÓN', m.presentacion) + `<label for="f5">CATEGORÍA *</label><select id="f5"><option value="0">Seleccione...</option>${cats.map(c => `<option value="${c.id}" ${c.id === m.categoriaId ? 'selected' : ''}>${esc(c.nombre)}</option>`).join('')}</select>` +
      campo('f6', 'PRECIO (RD$) *', m.precio, 'number', 'step="0.01" min="0"') + campo('f7', 'STOCK (UNIDADES) *', m.stock, 'number', 'min="0" step="1"') +
      `<div class="chk"><label class="chk"><input type="checkbox" id="f8" ${m.requiereReceta ? 'checked' : ''}> Requiere receta</label><label class="chk"><input type="checkbox" id="f9" ${m.controlado ? 'checked' : ''}> Controlado</label></div>` +
      campo('fa', 'LOTE *', m.lote) + campo('fb', 'FECHA DE VENCIMIENTO *', m.vence, 'date'),
      async () => {
        await api('/medicamentos', { cuerpo: { id: m.id, codigo: val('f1'), nombre: val('f2'), principioActivo: val('f3'), presentacion: val('f4'), categoriaId: +val('f5'), precio: val('f6'),
          stock: val('f7'), requiereReceta: $('#f8').checked, controlado: $('#f9').checked, idLote: m.idLote, lote: val('fa'), vence: val('fb') } });
        ir('INVENTARIO');
      });
  };
  if ($('#n')) $('#n').onclick = () => form();
  if ($('#e')) $('#e').onclick = () => sel && form(sel);
  if ($('#x')) $('#x').onclick = async () => {
    if (!sel || !confirm('¿Eliminar ' + sel.nombre + ' del inventario? Sus ventas anteriores se conservan.')) return;
    try { await api('/medicamentos/' + sel.id, { metodo: 'DELETE' }); ir('INVENTARIO'); } catch (e) { $('#er').textContent = e.message; }
  };
}

// ---------------------------------------------------------------- Clientes
async function vistaClientes(el) {
  const cl = await api('/clientes');
  let sel = null;
  el.innerHTML = `<h1>Clientes</h1><p class="muted">Registro de clientes para facturación y recetas.</p>
    <div class="fila">${puede('CLIENTES', 'CREAR') ? '<button class="btn p" id="n">＋ Nuevo cliente</button>' : ''}${puede('CLIENTES', 'EDITAR') ? '<button class="btn" id="e" disabled>Editar</button>' : ''}
    ${puede('CLIENTES', 'ELIMINAR') ? '<button class="btn d" id="x" disabled>Eliminar</button>' : ''}</div><p class="err" id="er"></p>
    <div id="t">${tabla([['Nombre', c => esc(c.nombre)], ['Cédula / RNC', c => esc(c.doc), 'sec'], ['Teléfono', c => esc(c.telefono)], ['Correo', c => esc(c.email), 'sec']], cl)}</div>`;
  seleccion($('#t'), cl, f => { sel = f; ['e', 'x'].forEach(i => { if ($('#' + i)) $('#' + i).disabled = false; }); });
  const form = c => {
    c = c || { id: 0, nombre: '', doc: '', telefono: '', email: '' };
    modal(c.id ? 'Editar cliente' : 'Nuevo cliente', campo('c1', 'NOMBRE *', c.nombre) + campo('c2', 'CÉDULA / RNC', c.doc) + campo('c3', 'TELÉFONO', c.telefono) + campo('c4', 'CORREO ELECTRÓNICO', c.email),
      async () => {
        if (!val('c1')) throw new Error('El nombre del cliente es obligatorio.');
        await api('/clientes', { cuerpo: { id: c.id, nombre: val('c1'), doc: val('c2'), telefono: val('c3'), email: val('c4') } });
        ir('CLIENTES');
      });
  };
  if ($('#n')) $('#n').onclick = () => form();
  if ($('#e')) $('#e').onclick = () => sel && form(sel);
  if ($('#x')) $('#x').onclick = async () => {
    if (!sel || !confirm('¿Eliminar a ' + sel.nombre + '?')) return;
    try { await api('/clientes/' + sel.id, { metodo: 'DELETE' }); ir('CLIENTES'); } catch (e) { $('#er').textContent = e.message; }
  };
}

// ---------------------------------------------------------------- Usuarios
async function vistaUsuarios(el) {
  const [us, roles] = await Promise.all([api('/usuarios'), api('/roles')]);
  let sel = null;
  el.innerHTML = `<h1>Usuarios y Roles</h1><p class="muted">Solo el Administrador gestiona cuentas. Las contraseñas se guardan con hash BCrypt.</p>
    <div class="fila">${puede('USUARIOS', 'CREAR') ? '<button class="btn p" id="n">＋ Nuevo usuario</button>' : ''}${puede('USUARIOS', 'EDITAR') ? '<button class="btn" id="e" disabled>Editar rol / estado</button><button class="btn" id="r" disabled>Restablecer 2FA</button>' : ''}</div><p class="err" id="er"></p>
    <div id="t">${tabla([['Usuario', u => esc(u.username)], ['Nombre', u => esc(u.nombre + ' ' + u.apellido)], ['Rol', u => esc(u.rol)], ['Estado', u => u.activo ? badge('Activo', 'ok') : badge('Desactivado', 'bad')],
      ['2FA', u => u.totp ? badge('Activo', 'ok') : badge('Pendiente', 'warn')],
      ['Bloqueo', u => u.bloqueado ? badge('Bloqueado' + (u.bloqueadoHasta ? ' · ' + u.bloqueadoHasta.replace('T', ' ') : ''), 'bad') : badge('Sin bloqueo', 'ok')]], us)}</div>`;
  seleccion($('#t'), us, f => { sel = f; if ($('#e')) $('#e').disabled = false; if ($('#r')) $('#r').disabled = false; });
  const form = u => {
    const nuevo = !u;
    u = u || { id: 0, nombre: '', apellido: '', username: '', email: '', licencia: '', rolId: 0, activo: true };
    modal(nuevo ? 'Nuevo usuario' : 'Editar usuario', campo('u1', 'NOMBRE *', u.nombre) + campo('u2', 'APELLIDO *', u.apellido) + campo('u3', 'USUARIO *', u.username, 'text', nuevo ? '' : 'disabled') +
      campo('u4', 'CORREO ELECTRÓNICO', u.email) + campo('u5', 'LICENCIA / MATRÍCULA', u.licencia) +
      `<label for="u6">ROL *</label><select id="u6"><option value="0">Seleccione...</option>${roles.map(r => `<option value="${r.id}" ${r.id === u.rolId ? 'selected' : ''}>${esc(r.nombre)}</option>`).join('')}</select>` +
      campo('u7', nuevo ? 'CONTRASEÑA *' : 'NUEVA CONTRASEÑA (opcional)', '', 'password', 'autocomplete="new-password"') +
      `<label class="chk"><input type="checkbox" id="u8" ${u.activo ? 'checked' : ''}> Cuenta activa</label>`,
      async () => {
        if (!+val('u6')) throw new Error('Seleccione un rol.');
        await api('/usuarios', { cuerpo: { id: u.id, nombre: val('u1'), apellido: val('u2'), username: val('u3') || u.username, email: val('u4'), licencia: val('u5'), rolId: +val('u6'), clave: $('#u7').value, activo: $('#u8').checked } });
        ir('USUARIOS');
      });
  };
  if ($('#n')) $('#n').onclick = () => form();
  if ($('#e')) $('#e').onclick = () => sel && form(sel);
  if ($('#r')) $('#r').onclick = async () => {
    if (!sel || !confirm('Se borrará la clave 2FA de ' + sel.username + '. Deberá escanear un QR nuevo en su próximo ingreso. ¿Continuar?')) return;
    try { await api('/usuarios/' + sel.id + '/reset2fa', { cuerpo: {} }); ir('USUARIOS'); } catch (e) { $('#er').textContent = e.message; }
  };
}

// ---------------------------------------------------------------- Compras
async function vistaCompras(el) {
  const [proveedores, meds, ordenes] = await Promise.all([api('/proveedores'), api('/medicamentos'), api('/compras')]);
  el.innerHTML = `<h1>Compras y proveedores</h1><p class="muted">Registre la recepción de medicamentos; el lote y las existencias se actualizan juntos.</p>
    <section class="panel purchase-panel"><h2>Recepción de compra</h2><p class="muted">La compra, su lote, el inventario y el stock se guardan en una sola operación.</p>
      <div class="purchase-grid"><div><label for="cp">PROVEEDOR</label><div class="fila purchase-provider"><select id="cp"><option value="">Proveedor</option>${proveedores.map(p => `<option value="${p.id}">${esc(p.nombre)}</option>`).join('')}</select>${puede('COMPRAS','CREAR') ? '<button class="btn" id="np">＋ Proveedor</button>' : ''}</div></div>
      <div><label for="cm">MEDICAMENTO</label><select id="cm"><option value="">Medicamento</option>${meds.map(m => `<option value="${m.id}">${esc(m.nombre)} · Stock ${m.stock}</option>`).join('')}</select></div>
      <div><label for="cc">CANTIDAD</label><input id="cc" type="number" min="1" step="1" placeholder="Unidades recibidas"></div>
      <div><label for="costo">COSTO UNITARIO</label><input id="costo" type="number" min="0.01" step="0.01" placeholder="Costo unitario (RD$)"></div>
      <div><label for="cl">LOTE</label><input id="cl" placeholder="Código del lote"></div>
      <div><label for="cv">VENCIMIENTO</label><input id="cv" type="date" min="${new Date().toISOString().slice(0,10)}" value="${new Date(Date.now()+365*86400000).toISOString().slice(0,10)}"></div></div>
      <p id="cer" class="err" role="alert"></p><button class="btn p" id="guardar-compra" ${puede('COMPRAS','CREAR') ? '' : 'disabled'}>Registrar compra y recibir existencias</button></section>
    <h2 class="chart-title">Compras recibidas recientemente</h2><div id="compras-tabla">${tabla([['Compra',o=>'OC-'+o.id],['Fecha',o=>esc(o.fecha)],['Proveedor',o=>esc(o.proveedor)],['Estado',o=>esc(o.estado)],['Total',o=>dinero(o.total)]],ordenes,'No hay compras registradas')}</div>`;
  if ($('#np')) $('#np').onclick = () => modal('Nuevo proveedor', campo('pn','NOMBRE *')+campo('pr','RNC')+campo('pt','TELÉFONO')+campo('pd','DIRECCIÓN'), async () => {
    if (!val('pn')) throw new Error('El nombre del proveedor es obligatorio.');
    await api('/proveedores',{cuerpo:{nombre:val('pn'),rnc:val('pr'),telefono:val('pt'),direccion:val('pd')}}); await ir('COMPRAS');
  });
  $('#guardar-compra').onclick = async () => {
    const error=$('#cer'); error.textContent=''; const btn=$('#guardar-compra'); btn.disabled=true;
    try {
      await api('/compras',{cuerpo:{proveedorId:+$('#cp').value,medicamentoId:+$('#cm').value,cantidad:+$('#cc').value,costo:+$('#costo').value,lote:val('cl'),vence:$('#cv').value}});
      await ir('COMPRAS');
    } catch(e) { error.textContent=e.message; btn.disabled=false; }
  };
}

// ---------------------------------------------------------------- Reportes
async function vistaReportes(el) {
  const hoy = new Date().toISOString().slice(0, 10), mes = hoy.slice(0, 8) + '01';
  const contenido = {
    Administrador: 'Ventas de todos los usuarios, inventario crítico y bitácora de accesos',
    Supervisor: 'Ventas de todos los usuarios e inventario crítico',
    'Encargado de Inventario': 'Inventario crítico (stock bajo y lotes por vencer)'
  }[yo.rol] || 'Sus propias ventas';
  el.innerHTML = `<h1>Reportes</h1><p class="muted">Genere un PDF con encabezado (sistema, fecha y usuario) y filtro por fechas.</p>
    <div class="panel" style="max-width:520px;margin-top:.8rem"><label>CONTENIDO SEGÚN SU ROL</label><p>${esc(contenido)}.</p>
    <div class="fila"><div><label for="d1">DESDE</label><input id="d1" type="date" value="${mes}"></div><div><label for="d2">HASTA</label><input id="d2" type="date" value="${hoy}"></div></div>
    <button class="btn p" id="g">📄 Generar reporte PDF</button><p id="m" class="muted"></p></div>`;
  $('#g').onclick = async () => {
    $('#g').disabled = true; $('#m').className = 'muted'; $('#m').textContent = 'Generando el reporte...';
    try {
      const b = await api('/reporte?desde=' + $('#d1').value + '&hasta=' + $('#d2').value, { blob: true });
      const a = document.createElement('a'); a.href = URL.createObjectURL(b); a.download = 'Reporte_FarmJM_' + hoy + '.pdf'; a.click();
      $('#m').textContent = 'Reporte generado y descargado.';
    } catch (e) { $('#m').className = 'err'; $('#m').textContent = e.message; }
    $('#g').disabled = false;
  };
}

// ---------------------------------------------------------------- Auditoría
async function vistaAuditoria(el) {
  const a = await api('/auditoria');
  const act = tabla([['Fecha y hora', x => esc(x.fecha), 'sec'], ['Usuario', x => esc(x.usuario), 'sec'], ['Módulo', x => esc(x.modulo)], ['Acción', x => esc(x.accion)]], a.actividad);
  const acc = tabla([['Fecha y hora', x => esc(x.fecha), 'sec'], ['Usuario', x => esc(x.usuario)], ['Resultado', x => x.resultado === 'EXITOSO' ? badge('Exitoso', 'ok') : badge('Fallido', 'bad')], ['Detalle', x => esc(x.detalle)]], a.accesos);
  el.innerHTML = `<h1>Auditoría & Logs</h1><p class="muted">Cada acción importante y cada inicio de sesión (exitoso o fallido) queda registrado.</p>
    <div class="tabs"><button class="btn on" id="t1">Actividad del sistema</button><button class="btn" id="t2">Bitácora de accesos</button></div><div id="c">${act}</div>`;
  const cambiar = (n, html) => { $('#t1').classList.toggle('on', n === 1); $('#t2').classList.toggle('on', n === 2); $('#c').innerHTML = html; };
  $('#t1').onclick = () => cambiar(1, act); $('#t2').onclick = () => cambiar(2, acc);
}

// ---------------------------------------------------------------- Caja
async function vistaCaja(el) {
  const c = await api('/caja');
  el.innerHTML = `<h1>Arqueo & Cierre de Caja</h1><div class="panel" style="max-width:480px;margin-top:.8rem">
    <p><b>${c.id ? 'Caja #' + String(c.id).padStart(3, '0') + ' — ' + (c.abierta ? 'Abierta' : 'Cerrada') : 'Sin caja abierta'}</b></p>
    <p class="muted">Monto base: ${dinero(c.base)} · Efectivo de ventas: ${dinero(c.efectivo)}</p>
    ${c.abierta ? `<p>Esperado en caja: <b>${dinero(c.base + c.efectivo)}</b></p>${campo('mc', 'EFECTIVO CONTADO (RD$)', '', 'number', 'min="0" step="0.01"')}<p class="err" id="er"></p><button class="btn p" id="ci">Cerrar caja</button>`
      : (puede('CAJA', 'CREAR') ? `${campo('mb', 'FONDO INICIAL (RD$)', '5000.00', 'number', 'min="0" step="0.01"')}<button class="btn p" id="ab">Abrir nueva caja</button><p class="err" id="er"></p>` : '')}</div><div id="r"></div>`;
  if ($('#ab')) $('#ab').onclick = async () => { try { await api('/caja/abrir', { cuerpo: { montoBase: +$('#mb').value } }); ir('CAJA'); } catch (e) { $('#er').textContent = e.message; } };
  if ($('#ci')) $('#ci').onclick = async () => {
    try {
      const r = await api('/caja/cerrar', { cuerpo: { contado: +$('#mc').value } });
      el.innerHTML = `<h1>Caja cerrada</h1><div class="panel" style="max-width:480px;margin-top:.8rem"><p>Esperado: ${dinero(r.esperado)}</p><p>Contado: ${dinero(r.contado)}</p><p><b>Diferencia: ${dinero(r.diferencia)}</b></p></div>`;
    } catch (e) { $('#er').textContent = e.message; }
  };
}

// ---------------------------------------------------------------- Punto de venta
async function vistaPos(el) {
  const [meds, cfg] = await Promise.all([api('/medicamentos'), api('/pos')]);
  const carrito = new Map();
  let metodo = 'Efectivo';
  const aseguradoras = ['Senasa Contributivo (80%)','Senasa Subsidiado (90%)','Primera ARS de Humano (80%)','Mapfre Salud ARS (80%)','ARS Universal (80%)','ARS Monumental (75%)'];
  el.innerHTML = `<h1>Punto de Venta</h1>${cfg.caja.abierta ? '' : '<p class="err">La caja está cerrada. Ábrala en el módulo Caja para poder facturar.</p>'}
    <div class="pos"><div><input id="q" placeholder="Buscar medicamento por nombre, código o principio activo" aria-label="Buscar"><div class="cat" id="cat"></div></div>
    <div class="orden"><h2>Orden de venta</h2><div class="cuerpo"><label for="tc">TIPO DE COMPROBANTE (NCF)</label><select id="tc">${cfg.comprobantes.map(c => `<option value="${c.id}">${esc(c.nombre)}</option>`).join('')}</select>
    <div id="lin"></div><section class="ars-box"><label class="chk"><input type="checkbox" id="ars-on"> 🛡 Cobertura de Seguro Médico (ARS)</label><div id="ars-fields" hidden>
      <label for="ars-name">ASEGURADORA (ARS)</label><select id="ars-name">${aseguradoras.map(a=>`<option>${esc(a)}</option>`).join('')}</select>
      <div class="ars-grid"><div><label for="ars-member">AFILIADO / CARNET</label><input id="ars-member" autocomplete="off" placeholder="No. de afiliado / NSS"></div><div><label for="ars-auth">AUTORIZACIÓN</label><input id="ars-auth" autocomplete="off" placeholder="No. de autorización"></div></div></div></section>
    <label for="ds">DESCUENTO</label><select id="ds"><option value="0">Sin descuento</option>${cfg.descuentos.map(d => `<option value="${d.id}" data-p="${d.porcentaje}">${esc(d.nombre)}</option>`).join('')}</select>
    <div id="tot"></div><div class="fila" id="pg">${['Efectivo', 'Tarjeta', 'Mixto'].map(m => `<button class="btn ${m === metodo ? 'p' : ''}" data-m="${m}">${m}</button>`).join('')}</div>
    <p class="err" id="er"></p><button class="btn p" id="pr" style="width:100%" disabled>PROCESAR FACTURA</button></div></div></div>`;
  const pintarCat = () => {
    const q = $('#q').value.toLowerCase();
    const f = meds.filter(m => !q || (m.nombre + m.codigo + m.principioActivo).toLowerCase().includes(q));
    $('#cat').innerHTML = f.map(m => `<button class="item" data-id="${m.id}"><span class="muted">${esc(m.codigo)}</span>${m.requiereReceta ? ' ' + badge('RECETA', 'warn') : ''}<b>${esc(m.nombre)}</b>
      <span class="muted">${esc(m.principioActivo)}</span><br><b>${dinero(m.precio)}</b> ${m.dias <= 30 ? badge(m.lote, 'bad') : m.dias <= 90 ? badge(m.lote, 'warn') : badge(m.lote, 'ok')}<br><span class="muted">Stock: ${m.stock}</span></button>`).join('') || '<p class="muted">Sin resultados</p>';
    $('#cat').querySelectorAll('.item').forEach(b => b.onclick = () => agregar(meds.find(m => m.id === +b.dataset.id)));
  };
  const agregar = m => {
    const n = carrito.get(m.id) || 0;
    if (n + 1 > m.stock) { $('#er').textContent = 'Stock insuficiente de ' + m.nombre + '.'; return; }
    if (n === 0 && m.requiereReceta && !confirm(m.nombre + ' requiere receta. ¿Verificó la receta del paciente?')) return;
    $('#er').textContent = ''; carrito.set(m.id, n + 1); pintarOrden();
  };
  const pintarOrden = () => {
    const filas = [...carrito].map(([id, n]) => ({ m: meds.find(x => x.id === id), n }));
    $('#lin').innerHTML = filas.length ? filas.map(f => `<div class="lin"><span><b>${esc(f.m.nombre)}</b><br><small class="muted">${dinero(f.m.precio)}</small></span>
      <button data-a="-" data-id="${f.m.id}" aria-label="Quitar uno">−</button><b>${f.n}</b><button data-a="+" data-id="${f.m.id}" aria-label="Agregar uno">+</button></div>`).join('') : '<p class="muted">Carrito vacío. Seleccione productos.</p>';
    $('#lin').querySelectorAll('button').forEach(b => b.onclick = () => {
      const id = +b.dataset.id, n = carrito.get(id) + (b.dataset.a === '+' ? 1 : -1), m = meds.find(x => x.id === id);
      if (n > m.stock) { $('#er').textContent = 'Stock insuficiente de ' + m.nombre + '.'; return; }
      if (n <= 0) carrito.delete(id); else carrito.set(id, n); pintarOrden();
    });
    const sub = filas.reduce((a, f) => a + f.m.precio * f.n, 0), p = +($('#ds').selectedOptions[0].dataset.p || 0), desc = sub * p / 100, base = Math.max(0,sub-desc);
    const pctArs = ($('#ars-name').value.match(/(\d+)%/)||[])[1]; const cobertura = $('#ars-on').checked ? Math.round(base * Number(pctArs) / 100 * 100) / 100 : 0;
    const itbis = (base-cobertura) * 0.18, total = base-cobertura+itbis;
    $('#tot').innerHTML = `<div class="tot"><span>Subtotal</span><span>${dinero(sub)}</span></div><div class="tot"><span>Descuento</span><span>- ${dinero(desc)}</span></div>
      ${$('#ars-on').checked ? `<div class="tot"><span>Cobertura ARS (${esc($('#ars-name').value.match(/\d+%/)[0])})</span><span>- ${dinero(cobertura)}</span></div>` : ''}
      <div class="tot"><span>ITBIS (18%)</span><span>${dinero(itbis)}</span></div><div class="tot g"><span>${$('#ars-on').checked?'COPAGO / TOTAL':'TOTAL'}</span><span>${dinero(total)}</span></div>`;
    $('#pr').disabled = !filas.length || !cfg.caja.abierta;
  };
  $('#q').oninput = pintarCat; $('#ds').onchange = pintarOrden;
  $('#ars-on').onchange = () => { $('#ars-fields').hidden = !$('#ars-on').checked; pintarOrden(); };
  $('#ars-name').onchange = pintarOrden;
  $('#pg').querySelectorAll('button').forEach(b => b.onclick = () => { metodo = b.dataset.m; $('#pg').querySelectorAll('button').forEach(x => x.classList.toggle('p', x === b)); });
  $('#pr').onclick = async () => {
    $('#pr').disabled = true; $('#er').textContent = '';
    try {
      let pagoEfectivo = 0, pagoTarjeta = 0;
      if (metodo === 'Mixto') {
        const filas = [...carrito].map(([id, cantidad]) => ({ m: meds.find(x => x.id === id), cantidad }));
        const subtotal = filas.reduce((s, f) => s + f.m.precio * f.cantidad, 0);
        const pct = +($('#ds').selectedOptions[0].dataset.p || 0);
        const base = subtotal-subtotal*pct/100, pctArs = Number(($('#ars-name').value.match(/(\d+)%/)||[])[1]||0);
        const cobertura = $('#ars-on').checked ? Math.round(base*pctArs)/100 : 0;
        const total = Math.round((base-cobertura)*1.18*100)/100;
        const entrada = prompt(`Total ${dinero(total)}. ¿Cuánto se paga en efectivo? (el resto será tarjeta)` , (total / 2).toFixed(2));
        if (entrada === null) { $('#pr').disabled = false; return; }
        pagoEfectivo = Number(entrada); pagoTarjeta = Math.round((total - pagoEfectivo) * 100) / 100;
        if (!Number.isFinite(pagoEfectivo) || pagoEfectivo <= 0 || pagoTarjeta <= 0) throw new Error('En pago mixto, efectivo y tarjeta deben ser mayores que cero y sumar el total.');
      }
      if ($('#ars-on').checked && (!val('ars-member') || !val('ars-auth'))) throw new Error('Para facturar con ARS debe ingresar el afiliado/carnet y la autorización electrónica.');
      const r = await api('/ventas', { cuerpo: { items: [...carrito].map(([id, cantidad]) => ({ id, cantidad })), comprobanteId: +$('#tc').value, descuentoId: +$('#ds').value, metodo, pagoEfectivo, pagoTarjeta,
        ars: $('#ars-on').checked ? $('#ars-name').value.replace(/\s*\(\d+%\)/,'') : '', afiliado: val('ars-member'), autorizacion: val('ars-auth'), arsPorcentaje: $('#ars-on').checked ? Number(($('#ars-name').value.match(/(\d+)%/)||[])[1]||0) : 0 } });
      alert('Factura procesada\nFactura: ' + r.numero + '\nNCF: ' + r.ncf + '\nTotal: ' + dinero(r.total));
      ir('POS');
    } catch (e) { $('#er').textContent = e.message; $('#pr').disabled = false; }
  };
  pintarCat(); pintarOrden();
}

// ---------------------------------------------------------------- arranque
(async () => {
  if (token) {
    try { yo = await api('/yo'); return vistaApp(); } catch (e) { token = null; sessionStorage.removeItem('fjm_token'); }
  }
  vistaLogin();
})();
