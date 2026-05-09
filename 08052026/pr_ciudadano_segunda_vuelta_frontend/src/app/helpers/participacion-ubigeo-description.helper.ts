import { formatPascalCaseInText } from "./basic-helpers/string.helper";
import { REGION_PERU, RegionValue } from "../interfaces/filtro-settings";
import { getTranslatedString } from "./basic-helpers/string.helper";

const UBIGEO_DESCRIPTION_I18N_KEYS = {
  descripcion_ambos_ambitos: "Participacion-Ciudadana.descripcionAmbosAmbitos",
  descripcion_peru: "Participacion-Ciudadana.descripcionPeru",
  descripcion_internacional: "Participacion-Ciudadana.descripcionInternacional",
  descripcion_departamento: "Participacion-Ciudadana.descripcionDepartamento",
  descripcion_provincia: "Participacion-Ciudadana.descripcionProvincia",
  descripcion_distrito: "Participacion-Ciudadana.descripcionDistrito",
  descripcion_continente: "Participacion-Ciudadana.descripcionContinente",
  descripcion_pais: "Participacion-Ciudadana.descripcionPais",
} as const;

export function getUbigeoDescriptionForDefaultRegion(regionValue: RegionValue): string {
  return regionValue === REGION_PERU
    ? getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_peru)
    : getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_internacional);
}

export function getUbigeoDescriptionForBothScopes(): string {
  return getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_ambos_ambitos);
}

export function getUbigeoDescriptionForNivel01(regionValue: RegionValue, departmentName: string) {
  if (!departmentName) {
    return "";
  }
  const formattedName = formatPascalCaseInText(departmentName);
  return regionValue === REGION_PERU
    ? getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_departamento).replace(
        "[departamento]",
        formattedName
      )
    : getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_continente).replace("[continente]", formattedName);
}

export function getUbigeoDescriptionForNivel02(regionValue: RegionValue, provinceName: string) {
  if (!provinceName) {
    return "";
  }
  const formattedName = formatPascalCaseInText(provinceName);
  return regionValue === REGION_PERU
    ? getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_provincia).replace("[provincia]", formattedName)
    : getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_pais).replace("[pais]", formattedName);
}

export function getUbigeoDescriptionForNivel03(districtName: string) {
  if (!districtName) {
    return "";
  }
  return getTranslatedString(UBIGEO_DESCRIPTION_I18N_KEYS.descripcion_distrito).replace(
    "[distrito]",
    formatPascalCaseInText(districtName)
  );
}
