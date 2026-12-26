// ContainerExtractor.ts — folds IR `Container` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { containerCss } from '../core/types/WireObjectCss';
import type { ContainerConfig } from './ContainerConfig';
export function extractContainer(properties: IRPropertyLike[]): ContainerConfig {
  return { value: foldLast(properties, 'Container', firstOf(containerCss)) };
}
