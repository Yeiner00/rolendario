// Regeneración desde los VectorDrawable vigentes; necesita Node y sharp ya instalado.
// ROLENDARIO_SHARP_MODULE permite usar el sharp del runtime local sin instalar dependencias.
const fs = require('node:fs/promises');
const path = require('node:path');
const sharp = require(process.env.ROLENDARIO_SHARP_MODULE || 'sharp');
const root = path.resolve(__dirname, '..');
const res = path.join(root, 'app/src/main/res');
const densities = [['mdpi', 48], ['hdpi', 72], ['xhdpi', 96], ['xxhdpi', 144], ['xxxhdpi', 192]];

async function validate() {
  let failures = 0;
  for (const [density, size] of densities) {
    for (const round of [false, true]) {
      const target = path.join(res, `mipmap-${density}`, `ic_launcher${round ? '_round' : ''}.webp`);
      try {
        const { data, info } = await sharp(target).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
        const alpha = (x, y) => data[(y * size + x) * 4 + 3];
        if (info.width !== size || info.height !== size || info.channels !== 4 ||
            alpha(Math.floor(size / 2), Math.floor(size / 2)) !== 255 ||
            [alpha(0, 0), alpha(size - 1, 0), alpha(0, size - 1), alpha(size - 1, size - 1)]
              .some(value => value !== (round ? 0 : 255))) throw new Error('Dimensiones o alfa incorrectos');
        console.log(`OK ${path.relative(root, target)} ${size}x${size}`);
      } catch (error) {
        failures++;
        console.error(`FAIL ${path.relative(root, target)}: ${error.message}`);
      }
    }
  }
  if (failures) throw new Error(`${failures}/10 recursos inválidos`);
}

function attribute(source, name) {
  const value = source.match(new RegExp(`android:${name}="([^"]+)"`));
  if (!value) throw new Error(`Falta android:${name}; revisar el conversor de vectores`);
  return value[1];
}

function vectorPaths(xml, prefix) {
  if (attribute(xml, 'viewportWidth') !== '108' || attribute(xml, 'viewportHeight') !== '108' ||
      /<(?:group|clip-path)\b/.test(xml)) throw new Error('Vector no soportado: revisar conversión');
  return [...xml.matchAll(/<path\b([\s\S]*?)(?:\/>|>([\s\S]*?)<\/path>)/g)].map(([, attrs, body], i) => {
    const data = attribute(attrs, 'pathData');
    if (!body) return `<path d="${data}" fill="${attribute(attrs, 'fillColor')}"/>`;
    const gradient = body.match(/<gradient\b([\s\S]*?)>([\s\S]*?)<\/gradient>/);
    if (!gradient || attribute(gradient[1], 'type') !== 'linear') throw new Error('Relleno no soportado');
    const stops = [...gradient[2].matchAll(/<item\b([\s\S]*?)\/>/g)].map(([, item]) =>
      `<stop offset="${attribute(item, 'offset')}" stop-color="${attribute(item, 'color')}"/>`).join('');
    const id = `${prefix}${i}`;
    return `<defs><linearGradient id="${id}" gradientUnits="userSpaceOnUse" ` +
      `x1="${attribute(gradient[1], 'startX')}" y1="${attribute(gradient[1], 'startY')}" ` +
      `x2="${attribute(gradient[1], 'endX')}" y2="${attribute(gradient[1], 'endY')}">${stops}</linearGradient></defs>` +
      `<path d="${data}" fill="url(#${id})"/>`;
  }).join('');
}

async function main() {
  if (process.argv.includes('--check')) return validate();
  const background = vectorPaths(await fs.readFile(path.join(res, 'drawable/ic_launcher_background.xml'), 'utf8'), 'bg');
  const foreground = vectorPaths(await fs.readFile(path.join(res, 'drawable/ic_launcher_foreground.xml'), 'utf8'), 'fg');
  if (!background || !foreground) throw new Error('Vector vacío');
  for (const [density, size] of densities) {
    for (const round of [false, true]) {
      const clip = round ? '<defs><clipPath id="mask"><circle cx="54" cy="54" r="54"/></clipPath></defs>' : '';
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">` +
        `${clip}<g${round ? ' clip-path="url(#mask)"' : ''}>${background}${foreground}</g></svg>`;
      const target = path.join(res, `mipmap-${density}`, `ic_launcher${round ? '_round' : ''}.webp`);
      await sharp(Buffer.from(svg), { density: 72 * size * 4 / 108 })
        .resize(size, size).webp({ lossless: true, effort: 6 }).toFile(target);
      console.log(`${path.relative(root, target)} ${size}x${size}`);
    }
  }
  await validate();
}
main().catch(error => { console.error(error); process.exitCode = 1; });
