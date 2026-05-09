import { PoliticalOrganizationItem } from '../interfaces/presidenciales.interfaces';

const POLITICAL_ORGANIZATION_ITEM_DEFAULT: PoliticalOrganizationItem = {
  nombreAgrupacionPolitica: '',
  codigoAgrupacionPolitica: 0,
  nombreCandidato: '',
  dniCandidato: '',
  totalVotosValidos: 0,
  porcentajeVotosValidos: 0,
  porcentajeVotosEmitidos: 0,
  urlAgrupacionImage: '',
  urlCandidateImage: '',
};

export const TAB_ORGANIZACION_POLITICA_PRESIDENTIALES_CONSTANTS = {
  politicalOrganizationItemDefault: { ...POLITICAL_ORGANIZATION_ITEM_DEFAULT },
};
