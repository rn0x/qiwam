import { Resvg } from '@resvg/resvg-js';
import fs from 'node:fs';
import path from 'node:path';

const [, , input, output, widthArg] = process.argv;
if (!input || !output) {
  console.error('usage: node render.mjs <in.svg> <out.png> [width]');
  process.exit(1);
}
const svg = fs.readFileSync(input, 'utf8');
const width = Number(widthArg || 1024);
const resvg = new Resvg(svg, {
  fitTo: { mode: 'width', value: width },
  background: 'rgba(0,0,0,0)',
  font: { loadSystemFonts: false },
});
const png = resvg.render().asPng();
fs.mkdirSync(path.dirname(output), { recursive: true });
fs.writeFileSync(output, png);
console.log('rendered', output, png.length, 'bytes');
