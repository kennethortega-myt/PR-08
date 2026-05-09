import { RegionValue } from "../interfaces/filtro-settings";
import { ElectionScope } from "../interfaces/hot-map.interfaces";
import { GEOGRAPHIC_SCOPE, GEOGRAPHIC_SCOPE_EXTRANJERA } from "./constantes";

/** Segunda vuelta presidencial: sin elecciones distritales tipo congreso. */
export function isSpecialElectionType(_electionId: number): boolean {
  return false;
}

export function getGeograpScopeByRegion(regionValue: RegionValue): number {
  return regionValue == "PERÚ" ? GEOGRAPHIC_SCOPE : GEOGRAPHIC_SCOPE_EXTRANJERA;
}

export function getGeograpScopeByScope(scope: ElectionScope): number {
  return scope == "peru" ? GEOGRAPHIC_SCOPE : GEOGRAPHIC_SCOPE_EXTRANJERA;
}
