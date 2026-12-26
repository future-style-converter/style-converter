// ContainerNameExtractor.ts — folds IR `ContainerName` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { containerCss } from '../core/types/WireObjectCss';
import type { ContainerNameConfig } from './ContainerNameConfig';
export function extractContainerName(properties: IRPropertyLike[]): ContainerNameConfig {
  return { value: foldLast(properties, 'ContainerName', firstOf(containerCss)) };
}
