import { Routes } from "@angular/router";
import { PATHS } from "../../../settings/app.routes.settings";
import { ResumenGeneralComponent } from "./resumen-general/resumen-general.component";
import { PresidencialesComponent } from "./presidenciales/presidenciales.component";
import { ParticipacionCiudadanaComponent } from "./participacion-ciudadana/participacion-ciudadana.component";
import { ActasComponent } from "./actas/actas.component";
import { ReportesAutomaticosComponent } from "./reportes-automaticos/reportes-automaticos.component";
import { PreguntasFrecuentesComponent } from "./preguntas-frecuentes/preguntas-frecuentes.component";
import { SitemapComponent } from "./sitemap/sitemap.component";

export const eleccionesGeneralesRoutes: Routes = [
  { path: "", pathMatch: "full", redirectTo: PATHS.resumen_general },
  {
    path: PATHS.resumen_general,
    component: ResumenGeneralComponent,
  },
  {
    path: PATHS.presidenciales,
    component: PresidencialesComponent,
  },
  {
    path: PATHS.participacion_ciudadana,
    component: ParticipacionCiudadanaComponent,
  },
  {
    path: PATHS.actas,
    component: ActasComponent,
  },
  {
    path: PATHS.reportes_automaticos,
    component: ReportesAutomaticosComponent,
  },
  {
    path: PATHS.faq,
    component: PreguntasFrecuentesComponent,
  },
  {
    path: PATHS.sitemap,
    component: SitemapComponent,
  },
];
