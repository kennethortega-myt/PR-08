import { GeographicalLocationNameItem } from '../interfaces/presidenciales.interfaces';

const GEOGRAPHICAL_LOCATION_NAME_ITEM_DEFAULT: GeographicalLocationNameItem = {
  nombreAgrupacionPolitica: '',
  nombreCandidato: '',
  dniCandidato: '',
  totalVotosValidos: 0,
  porcentajeVotosValidos: 0,
  porcentajeVotosEmitidos: 0,
  totalCandidatos: 0,
  urlCandidateImage: '',
  urlAgrupacionImage: '',
};

export const TAB_UBICACION_GEOGRAFICA_PRESIDENTIALES_CONSTANTS = {
  geographicalLocationNameItemDefault: { ...GEOGRAPHICAL_LOCATION_NAME_ITEM_DEFAULT },
};
