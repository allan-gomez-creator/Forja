const { test, expect } = require('@playwright/test');
const { mockSupabase, openApp, demo } = require('./helpers');

const withName = () => Object.assign(demo(), { name: 'Prueba' });

test('sin sesión solo se ve el login', async ({ page }) => {
  await mockSupabase(page);
  const errors = await openApp(page, { loggedIn: false });
  await expect(page.locator('#auth')).toBeVisible();
  await expect(page.locator('#aSkip')).toHaveCount(0);
  expect(errors).toEqual([]);
});

test('login: contraseña incorrecta y luego correcta', async ({ page }) => {
  await mockSupabase(page);
  await openApp(page, { loggedIn: false, data: withName() });
  await page.fill('#aEmail', 'prueba@forja.app');
  await page.fill('#aPass', 'mala');
  await page.click('#aGo');
  await expect(page.locator('#aErr')).toHaveText('Correo o contraseña incorrectos');
  await page.fill('#aPass', 'Buena#2026');
  await page.click('#aGo');
  await expect(page.locator('#auth')).toBeHidden();
  await expect(page.locator('#hi')).toHaveText('Hola, Prueba');
});

test('la contraseña nueva exige mayúscula, número y símbolo', async ({ page }) => {
  await mockSupabase(page);
  await openApp(page, { loggedIn: false });
  await page.click('#aMode');
  await page.fill('#aEmail', 'nuevo@forja.app');
  await page.fill('#aPass', 'debil');
  await page.click('#aGo');
  await expect(page.locator('#aErr')).toHaveText('La contraseña no cumple todas las reglas');
});

test('una serie por encima de la marca muestra récord', async ({ page }) => {
  await mockSupabase(page);
  const errors = await openApp(page, { data: withName() });
  await page.click('#go');
  await page.evaluate(() => go(1));
  await page.fill('#kg-0-0', '300');
  await page.fill('#r-0-0', '5');
  await page.click('.set[data-j="0"][data-k="0"] .okb');
  await expect(page.locator('#spr')).toBeVisible();
  await expect(page.locator('#spr')).toContainText('¡Récord!');
  await expect(page.locator('.set[data-j="0"][data-k="0"]')).toHaveClass(/pr/);
  expect(errors).toEqual([]);
});

test('la nota de un ejercicio se guarda y se sincroniza', async ({ page }) => {
  const sent = await mockSupabase(page);
  await openApp(page, { data: withName() });
  await page.click('#go');
  await page.evaluate(() => go(1));
  await page.click('.exn[data-nj="0"] [data-note]');
  await page.fill('.exn[data-nj="0"] textarea', 'Asiento en 4 <b>x</b>');
  await page.click('.exn[data-nj="0"] [data-nsave]');
  await expect(page.locator('.exn[data-nj="0"] .nt span')).toHaveText('Asiento en 4 <b>x</b>');
  await expect(page.locator('.exn .nt b')).toHaveCount(0); // se muestra como texto, sin HTML
  await expect.poll(() => sent.some(b => b.includes('Asiento en 4')), { timeout: 8000 }).toBe(true);
});

test('el apodo se pide una vez y sale en el saludo', async ({ page }) => {
  await mockSupabase(page);
  await openApp(page);
  await expect(page.locator('#nick')).toBeVisible();
  await page.fill('#nkIn', 'Jallank');
  await page.click('#nkGo');
  await expect(page.locator('#hi')).toHaveText('Hola, Jallank');
});

test('Constancia: récords, calendario y resumen semanal sin errores', async ({ page }) => {
  await mockSupabase(page);
  const errors = await openApp(page, { data: withName() });
  await page.click('#tabs button[data-t="prog"]');
  await expect(page.locator('#recs .rec').first()).toBeVisible();
  await page.click('#calOpen');
  await expect(page.locator('#cal .mo')).toHaveCount(12);
  await page.click('#calx');
  await page.click('#wkSum2');
  await page.click('#s7p'); // semana anterior: siempre tiene sesiones en los datos de ejemplo
  await expect(page.locator('#s7b .mus li')).toHaveCount(10);
  expect(errors).toEqual([]);
});

test('cuenta nueva: confirma con código, bienvenida y elige rutina', async ({ page }) => {
  await page.route('https://qwtayqwnzugomnobgyxw.supabase.co/**', async (route, req) => {
    const u = req.url();
    if (u.endsWith('/auth/v1/signup')) return route.fulfill({ status: 200, contentType: 'application/json', body: '{"id":"u-nueva"}' });
    if (u.endsWith('/auth/v1/verify')) return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ access_token: 'AT', refresh_token: 'RT', expires_in: 3600, user: { id: 'u-nueva', email: 'nueva@forja.app' } }) });
    if (u.includes('/rest/v1/forja_data') && req.method() === 'GET') return route.fulfill({ status: 200, contentType: 'application/json', body: '[]' });
    return route.fulfill({ status: 200, contentType: 'application/json', body: '{"external":{"google":false}}' });
  });
  const errors = await openApp(page, { loggedIn: false, data: null });
  await page.click('#aMode');
  await page.fill('#aEmail', 'nueva@forja.app');
  await page.fill('#aPass', 'Nueva#2026');
  await page.click('#aGo');
  await expect(page.locator('#aGoL')).toHaveText('Confirmar cuenta');
  await page.fill('#aCode', '123456');
  await page.click('#aGo');
  await expect(page.locator('#onb')).toBeVisible();
  await page.click('#onbGo');
  await page.fill('#onbName', 'Valen');
  await page.click('#onbGo');
  await page.click('[data-rt="gluteo"]');
  await page.click('#onbGo');
  await page.click('#onbGo');
  await expect(page.locator('#onbT')).toContainText('Valen');
  await page.click('#onbBack'); // "Ahora no": sin recorrido
  await expect(page.locator('#onb')).toBeHidden();
  await expect(page.locator('#hname')).toHaveText('Pierna y glúteo');
  await expect(page.locator('#hi')).toHaveText('Hola, Valen');
  expect(errors).toEqual([]);
});

test('mapa del cuerpo: se pinta por series y muestra el detalle al tocar', async ({ page }) => {
  await mockSupabase(page);
  const errors = await openApp(page, { data: withName() });
  await page.click('#tabs button[data-t="prog"]');
  const pecho = page.locator('#bMap .bm[data-m="Pecho"]');
  await expect(pecho).toHaveAttribute('data-l', /[1-4]/); // los datos de ejemplo tienen pecho esta semana
  await pecho.locator('path').first().click();
  await expect(page.locator('#bInfo')).toContainText('Pecho');
  await page.click('#bPer [data-bp="90"]');
  await expect(page.locator('#bInfo')).toContainText('por semana en promedio');
  expect(errors).toEqual([]);
});

test('biblioteca: cambiar a una rutina de 6 días sin perder sesiones', async ({ page }) => {
  await mockSupabase(page);
  const data = withName();
  const n = data.sessions.length;
  const errors = await openApp(page, { data });
  await page.click('#tabs button[data-t="plan"]');
  await page.click('#plLib');
  await page.click('[data-rf="6"]');
  await expect(page.locator('#rtsL [data-rt]')).toHaveCount(1);
  await page.click('[data-rt="ppl"]');
  await page.click('#onbGo');
  await expect(page.locator('#plTtl')).toHaveText('Plan de 6 días');
  await page.click('#tabs button[data-t="hoy"]');
  await expect(page.locator('#pick [data-d]')).toHaveCount(6);
  // de vuelta a la rutina original: el plan vuelve a 4 días y las sesiones siguen ahí
  await page.click('#tabs button[data-t="plan"]');
  await page.click('#plLib');
  await page.click('[data-rt="fuerza"]');
  await page.click('#onbGo');
  await expect(page.locator('#plTtl')).toHaveText('Plan de 4 días');
  const saved = await page.evaluate(() => JSON.parse(localStorage.getItem('entreno.v1')).sessions.length);
  expect(saved).toBe(n);
  expect(errors).toEqual([]);
});

test('entrenamiento libre: elegir ejercicios, crear uno propio y guardar', async ({ page }) => {
  await mockSupabase(page);
  const errors = await openApp(page, { data: withName() });
  const before = await page.textContent('#goLbl');
  await page.click('#free');
  await page.fill('#fxq', 'hip thrust');
  await page.click('#fxl .fxi[data-fx]');
  await page.fill('#fxq', 'Muscle up');
  await page.click('[data-fxnew]');
  await expect(page.locator('#fxgoL')).toHaveText('Empezar con 2 ejercicios');
  await page.click('#fxgo');
  await expect(page.locator('#rday')).toHaveText('Entrenamiento libre');
  await expect(page.locator('#segs i')).toHaveCount(4); // calentamiento, 2 ejercicios y estiramiento
  await page.evaluate(() => finish());
  await page.click('#ssave');
  const last = await page.evaluate(() => JSON.parse(localStorage.getItem('entreno.v1')).sessions.at(-1));
  expect(last.day).toBe(0);
  expect(last.ex.map(e => e.n)).toEqual(['Hip thrust', 'Muscle up']);
  await expect(page.locator('#goLbl')).toHaveText(before); // no cambia el orden de la rutina
  expect(errors).toEqual([]);
});

test('amigos: código, agregar, aceptar y comparar', async ({ page }) => {
  const monday = (() => { const d = new Date(); d.setDate(d.getDate() - ((d.getDay() + 6) % 7)); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; })();
  const list = [
    { user_id: 'u-valen', nick: 'Valen', state: 'in', share: false, stats: null },
    { user_id: 'u-sebas', nick: 'Sebas', state: 'friend', share: true, stats: { v: 1, wkm: monday, wk: 2, goal: 4, cur: 3, best: 5, n: 20, pr: 8, rt: 'Push Pull Legs', m7: { Pecho: 9 }, m30: { Pecho: 10 }, upd: Date.now() } },
  ];
  const calls = [];
  await mockSupabase(page);
  await page.route('**/rest/v1/rpc/**', async (route, req) => {
    const fn = req.url().split('/rpc/')[1];
    const body = JSON.parse(req.postData() || '{}');
    calls.push([fn, body]);
    const json = v => route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(v) });
    if (fn === 'forja_me') return json('QK7M3PXA');
    if (fn === 'forja_friends_list') return json(list);
    if (fn === 'forja_add_friend') {
      if (body.p_code === 'ZZZZZZZZ') return route.fulfill({ status: 400, contentType: 'application/json', body: '{"message":"codigo no encontrado"}' });
      list.push({ user_id: 'u-juan', nick: 'Juan', state: 'out', share: false, stats: null });
      return json('Juan');
    }
    if (fn === 'forja_answer_friend') { list[0].state = 'friend'; return route.fulfill({ status: 204, body: '' }); }
    return route.fulfill({ status: 204, body: '' });
  });
  const errors = await openApp(page, { data: withName() });
  await page.click('#brand');
  await expect(page.locator('#frCode')).toHaveText('QK7M-3PXA');
  await page.fill('#frIn', 'zzzzzzzz');
  await page.click('#frGo');
  await expect(page.locator('#frErr')).toContainText('No encontramos ese código');
  await page.fill('#frIn', 'JU4N2345');
  await page.click('#frGo');
  await expect(page.locator('#frList')).toContainText('Juan');
  await page.click('[data-fa="u-valen"]');
  await expect(page.locator('[data-fc="u-valen"]')).toBeVisible();
  // compartir manda el resumen; sin compartir no manda nada
  expect(calls.filter(c => c[0] === 'forja_me').every(c => !c[1].p_share && Object.keys(c[1].p_stats).length === 0)).toBe(true);
  await page.click('#frShare');
  await expect.poll(() => calls.filter(c => c[0] === 'forja_me' && c[1].p_share).length).toBe(1);
  await page.click('[data-fc="u-sebas"]');
  await expect(page.locator('#cmpT')).toHaveText('Tú y Sebas');
  await expect(page.locator('#cmpb .bfig')).toHaveCount(4);
  expect(errors).toEqual([]);
});
