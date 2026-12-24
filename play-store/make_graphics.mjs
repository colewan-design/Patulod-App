// Makes the Play Store images from raw app screenshots (raw/<app>-<n>.png, any Android phone):
//
//   node play-store/make_graphics.mjs
//
// Needs Playwright and Chrome; set PLAYWRIGHT to a node_modules folder that has it if this one doesn't.
import { createRequire } from "node:module";
import { existsSync, mkdirSync, readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const { chromium } = createRequire(join(process.env.PLAYWRIGHT ?? join(here, "node_modules"), "/"))("playwright");
const data = (path, type) => `data:${type};base64,${readFileSync(join(here, path)).toString("base64")}`;
const mark = (color) => readFileSync(join(here, "../website/public/assets/patulod-mark.svg"), "utf8").replace(/fill="#6EAC01"/g, `fill="${color}"`);
const font = data("../android/core/designsystem/src/main/res/font/plus_jakarta_sans.ttf", "font/ttf");

const apps = {
  customer: {
    ink: "#000", paper: "#fff", stage: "#efefef",
    feature: ["Errands, handled by<br>someone nearby.", "Baguio City · La Trinidad"],
    shots: ["Post an errand in a minute", "Compare offers and choose your rider", "Know the bike, plate and rating", "Follow it to your door", "Sort out the details in chat"],
  },
  rider: {
    ink: "#fff", paper: "#000", stage: "#000",
    feature: ["Name your fee.<br>Keep all of it.", "Komyuter Rider · Baguio City · La Trinidad"],
    shots: ["Errands near you, as they’re posted", "Quote your own fee", "Every step, one tap", "Your ratings and what you earned"],
  },
};

const page = (body, css) => `<!doctype html><meta charset="utf-8"><style>
@font-face { font-family: Jakarta; src: url(${font}); font-weight: 200 800; }
* { box-sizing: border-box; margin: 0; } body { font-family: Jakarta; overflow: hidden; } svg { display: block; width: 100%; height: 100%; } ${css}</style>${body}`;

const browser = await chromium.launch({ channel: "chrome" });
async function draw(path, width, height, html) {
  const tab = await browser.newPage({ viewport: { width, height } });
  await tab.setContent(html, { waitUntil: "load" });
  await tab.evaluate(() => document.fonts.ready);
  await tab.screenshot({ path: join(here, path) }); // No alpha: Play refuses it on screenshots.
  await tab.close();
  console.log(path);
}

for (const [app, look] of Object.entries(apps)) {
  mkdirSync(join(here, app, "screenshots"), { recursive: true });
  await draw(`${app}/icon-512.png`, 512, 512, page(`<div>${mark(look.ink)}</div>`, `body { background: ${look.paper}; display: grid; place-items: center; height: 512px; } div { width: 340px; height: 313px; }`));
  await draw(`${app}/feature-1024x500.png`, 1024, 500, page(
    `<main><div class="m">${mark(look.ink)}</div><h1>${look.feature[0]}</h1><p>${look.feature[1]}</p></main>`,
    `body { background: ${look.paper}; color: ${look.ink}; height: 500px; display: grid; place-items: center; text-align: center; } .m { width: 150px; height: 138px; margin: 0 auto 26px; } h1 { font-size: 62px; font-weight: 700; line-height: 1.08; letter-spacing: -0.035em; } p { margin-top: 20px; font-size: 24px; opacity: 0.7; }`));
  for (const [i, caption] of look.shots.entries()) {
    const raw = `raw/${app}-${i + 1}.png`;
    if (!existsSync(join(here, raw))) { console.log(`missing ${raw}`); continue; }
    await draw(`${app}/screenshots/${i + 1}.png`, 1080, 1920, page(
      `<h1>${caption}</h1><img src="${data(raw, "image/png")}">`,
      `body { background: ${look.stage}; color: ${look.ink}; height: 1920px; text-align: center; } h1 { height: 300px; padding: 0 90px; display: grid; place-content: center; font-size: 68px; font-weight: 700; line-height: 1.1; letter-spacing: -0.035em; text-wrap: balance; } img { width: 730px; border-radius: 62px; border: 10px solid ${app === "rider" ? "#3a3a3a" : "#000"}; }`));
  }
}
await browser.close();
