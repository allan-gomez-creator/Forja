const path = require('path');
const { pathToFileURL } = require('url');

const APP = pathToFileURL(path.join(__dirname, '..', 'web', 'index.html')).href;
const SB = 'https://qwtayqwnzugomnobgyxw.supabase.co/**';
/** Datos de ejemplo movidos en el tiempo para que la última sesión sea de ayer (así las pruebas no dependen de la fecha). */
function demo() {
  const d = JSON.parse(JSON.stringify(require('./fixtures/demo.json')));
  const last = d.sessions.reduce((a, s) => (s.date > a ? s.date : a), '');
  const y = new Date(); y.setDate(y.getDate() - 1);
  const shift = Math.round((Date.UTC(y.getFullYear(), y.getMonth(), y.getDate()) - Date.parse(last + 'T00:00:00Z')) / 864e5);
  const mv = s => { const t = new Date(Date.parse(s + 'T00:00:00Z') + shift * 864e5); return t.toISOString().slice(0, 10); };
  for (const s of d.sessions) { s.date = mv(s.date); s.t0 += shift * 864e5; s.end += shift * 864e5; }
  for (const m of d.meas || []) m.date = mv(m.date);
  d.onb = 1; d.tours = { main: 1, run0: 1, run1: 1 }; // cuenta que ya existía: sin bienvenida ni recorridos
  return d;
}

/** Simula Supabase: login, guardar y leer datos. Devuelve lo que la app envió. */
async function mockSupabase(page, { remote = [] } = {}) {
  const sent = [];
  await page.route(SB, async (route, req) => {
    const url = req.url();
    if (url.includes('grant_type=password')) {
      const { email, password } = JSON.parse(req.postData() || '{}');
      if (password === 'mala') {
        return route.fulfill({ status: 400, contentType: 'application/json', body: JSON.stringify({ error_code: 'invalid_credentials', msg: 'Invalid login credentials' }) });
      }
      return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ access_token: 'AT', refresh_token: 'RT', expires_in: 3600, user: { id: 'u-prueba', email } }) });
    }
    if (url.endsWith('/auth/v1/settings')) return route.fulfill({ status: 200, contentType: 'application/json', body: '{"external":{"google":false}}' });
    if (url.includes('/rest/v1/forja_data') && req.method() === 'GET') return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(remote) });
    if (url.includes('/rest/v1/forja_data')) { sent.push(req.postData() || ''); return route.fulfill({ status: 201, body: '' }); }
    return route.fulfill({ status: 200, contentType: 'application/json', body: '{}' });
  });
  return sent;
}

/** Abre la app con datos de ejemplo y sesión iniciada (o sin sesión si loggedIn es false). */
async function openApp(page, { data = demo(), loggedIn = true } = {}) {
  const errors = [];
  page.on('pageerror', e => errors.push(String(e)));
  await page.addInitScript(([d, li]) => {
    if (sessionStorage.getItem('seeded')) return;
    sessionStorage.setItem('seeded', '1');
    if (d) localStorage.setItem('entreno.v1', JSON.stringify(d));
    if (li) localStorage.setItem('forja.auth', JSON.stringify({ at: 'AT', rt: 'RT', exp: Date.now() + 3e6, uid: 'u-prueba', email: 'prueba@forja.app' }));
  }, [data, loggedIn]);
  await page.goto(APP);
  return errors;
}

module.exports = { mockSupabase, openApp, demo };
