import path from 'node:path';

export function includeNativeAsset(relative) {
  return relative !== 'sound/wip'
    && !relative.startsWith('sound/wip/')
    && path.basename(relative) !== '.DS_Store'
    && !relative.endsWith('.md');
}
