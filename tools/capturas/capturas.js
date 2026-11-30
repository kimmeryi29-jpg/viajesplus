// Pantallazos de la aplicación para el README (rama aparte, no va a main).
const { chromium } = require('playwright');
const BASE = 'http://localhost:8080';
const CLAVE = 'viajes2026';
(async () => {
  const browser = await chromium.launch();
  const nueva = async () => (await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: 'es-CO' })).newPage();
  const foto = async (p, n) => { await p.waitForTimeout(800); await p.screenshot({ path: `capturas/${n}.png` }); console.log('ok', n); };
  const entrar = async (p, u) => {
    await p.goto(BASE + '/login'); await p.fill('#username', u); await p.fill('#password', CLAVE);
    await Promise.all([p.waitForNavigation(), p.click('button[type=submit]')]);
  };
  const paso = async (n, f) => { try { await f(); } catch (e) { console.log('fallo', n, e.message); } };
  const pub = await nueva();
  await paso('inicio', async () => { await pub.goto(BASE + '/'); await foto(pub, '01-inicio'); });
  await paso('paquetes', async () => { await pub.goto(BASE + '/paquetes'); await foto(pub, '02-paquetes'); });
  await paso('login', async () => { await pub.goto(BASE + '/login'); await foto(pub, '03-login'); });
  const cli = await nueva();
  await paso('cliente', async () => { await entrar(cli, 'cliente'); await cli.goto(BASE + '/mis-reservas'); await foto(cli, '04-mis-reservas'); });
  const ag = await nueva();
  await paso('agente', async () => { await entrar(ag, 'agente'); await ag.goto(BASE + '/agente/bandeja'); await foto(ag, '05-bandeja-agente'); });
  const co = await nueva();
  await paso('coordinador', async () => { await entrar(co, 'coordinador'); await co.goto(BASE + '/coordinador/salidas'); await foto(co, '06-coordinador'); });
  const ge = await nueva();
  await paso('gerente', async () => { await entrar(ge, 'gerente'); await ge.goto(BASE + '/gerente/reporte'); await foto(ge, '07-reporte-gerente'); });
  await paso('swagger', async () => { await pub.goto(BASE + '/swagger-ui.html'); await pub.waitForTimeout(3000); await foto(pub, '08-swagger'); });
  await browser.close();
})();
