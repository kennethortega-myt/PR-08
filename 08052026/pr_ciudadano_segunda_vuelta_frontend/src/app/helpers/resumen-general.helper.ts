import { MENU_ELECTION_ICONS_KEYS } from "../settings/icon-keys.settings";
import { getElectionByIconKey } from "./encrypt-storage-eleccion";

export const RESUMEN_GENERAL_TITLE = {
  [MENU_ELECTION_ICONS_KEYS.presidenciales]: getElectionByIconKey("presidenciales").descripcion,
  [MENU_ELECTION_ICONS_KEYS.revocatoria]: getElectionByIconKey("revocatoria").descripcion,
  [MENU_ELECTION_ICONS_KEYS.revocatoria_distrital]: getElectionByIconKey("revocatoria_distrital").descripcion,
};
