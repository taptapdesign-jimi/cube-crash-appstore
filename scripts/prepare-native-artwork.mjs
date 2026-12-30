import { cp, mkdir, mkdtemp, readdir, readFile, rename, rm } from 'node:fs/promises';
import { constants } from 'node:fs';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { includeNativeAsset } from './native-asset-package.mjs';

const root = path.resolve(import.meta.dirname, '..');
const source = path.join(root, 'assets');
const standalone = path.join(root, 'native/standalone');
const bundle = path.join(standalone, 'Stack to Six/NativeAssets.bundle');
const destination = path.join(bundle, 'assets');

async function inventory(directory, filter, prefix = '') {
  const result = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const relative = prefix ? prefix + '/' + entry.name : entry.name;
    if (!filter(relative)) continue;
    if (entry.isDirectory()) result.push(...await inventory(path.join(directory, entry.name), filter, relative));
    else if (entry.isFile()) result.push(relative);
  }
  return result.sort();
}

await mkdir(bundle, { recursive: true });
// Stage outside the Xcode resource group so no partial copy enters a build.
const work = await mkdtemp(path.join(standalone, '.native-artwork-'));
const staged = path.join(work, 'assets');
const previous = path.join(work, 'previous');
let savedPrevious = false;
try {
  await cp(source, staged, {
    recursive: true,
    mode: constants.COPYFILE_FICLONE,
    filter: file => includeNativeAsset(path.relative(source, file)),
  });
  const originals = await inventory(source, includeNativeAsset);
  const copied = await inventory(staged, () => true);
  if (!originals.length || JSON.stringify(originals) !== JSON.stringify(copied)) {
    throw new Error('Native artwork inventory differs from the intended package');
  }
  const hash = async file => createHash('sha256').update(await readFile(file)).digest('hex');
  for (const file of originals) {
    if (await hash(path.join(source, file)) !== await hash(path.join(staged, file))) {
      throw new Error(`Native artwork bytes differ: ${file}`);
    }
  }
  try {
    await rename(destination, previous);
    savedPrevious = true;
  } catch (error) {
    if (error.code !== 'ENOENT') throw error;
  }
  await rename(staged, destination);
  savedPrevious = false;
  console.log(`PASS: ${originals.length} byte-exact Native assets in the clean package.`);
} catch (error) {
  if (savedPrevious) {
    await rename(previous, destination);
    savedPrevious = false;
  }
  throw error;
} finally {
  if (!savedPrevious) await rm(work, { recursive: true, force: true });
}
