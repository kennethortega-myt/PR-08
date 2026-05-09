import { MENU_ELECTION_ICONS_KEYS } from "../settings/icon-keys.settings";
import { formatPascalCaseInText } from "./basic-helpers/string.helper";
import { getElectionByIconKey } from "./encrypt-storage-eleccion";

export const SHARE_ELECTION_TITLE = {
  [MENU_ELECTION_ICONS_KEYS.presidenciales]: formatPascalCaseInText(getElectionByIconKey("presidenciales")?.nombre),
  [MENU_ELECTION_ICONS_KEYS.revocatoria]: getElectionByIconKey("revocatoria")?.nombre,
};
