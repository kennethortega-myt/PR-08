import { URL_PATHS_TO_REDIRECT } from "../../settings/app.routes.settings";

export const IFRAMES = {
  presidenciales: `
    <iframe id="resultadosOnpe-presidenciales" title="Presentación de resultados
    electorales" width="100%" height="auto"
    src="${window.location.hostname}/#${URL_PATHS_TO_REDIRECT.presidenciales}">
    </iframe>
  `,
};
