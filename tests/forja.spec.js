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
