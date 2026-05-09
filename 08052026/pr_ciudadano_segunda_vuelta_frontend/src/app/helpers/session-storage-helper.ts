import { URL_PATHS_TO_REDIRECT } from "../settings/app.routes.settings";
import { getSessionStorageBy, setSessionStorageBy } from "../settings/session-storage.settings";

export function setResumenGeneralUrlInSessionStorage() {
  setSessionStorageBy("url", URL_PATHS_TO_REDIRECT.resumen);
}

export function setPresidencialesUrlInSessionStorage() {
  setSessionStorageBy("url", URL_PATHS_TO_REDIRECT.presidenciales);
}

export function getCurrentUrlFromSessionStorage(): string {
  return getSessionStorageBy("url") ?? "";
}
