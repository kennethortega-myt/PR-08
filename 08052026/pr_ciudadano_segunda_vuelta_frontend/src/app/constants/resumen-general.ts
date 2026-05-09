import { CandidateGeneralSummary } from '../interfaces/resumen-general.interfaces';

const CANDIDATE_GENERAL_SUMMARY_DEFAULT: CandidateGeneralSummary = {
  codigoAgrupacionPolitica: 0,
  dniCandidato: '',
  nombreAgrupacionPolitica: '',
  nombreCandidato: '',
  porcentajeVotosEmitidos: 0,
  porcentajeVotosValidos: 0,
  totalVotosValidos: 0,
};

export const RESUMEN_GENERAL_CONSTANTS = {
  candidateDefault: { ...CANDIDATE_GENERAL_SUMMARY_DEFAULT },
};
