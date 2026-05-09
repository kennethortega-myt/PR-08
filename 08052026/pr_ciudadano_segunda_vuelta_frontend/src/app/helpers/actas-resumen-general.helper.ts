import { MAIN_ELECTION_IDS } from "./constantes";
import { getElectionByIconKey, getElectionByIdElection } from "./encrypt-storage-eleccion";

export const ACTAS_RESUMEN_GENERAL_TITLE = {
  [MAIN_ELECTION_IDS.presidenciales]: getElectionByIconKey("presidenciales")?.nombre,
  [MAIN_ELECTION_IDS.diputados]: getElectionByIdElection(MAIN_ELECTION_IDS.diputados)?.nombre,
  [MAIN_ELECTION_IDS.senadores_27]: getElectionByIdElection(MAIN_ELECTION_IDS.senadores_27)?.nombre,
  [MAIN_ELECTION_IDS.senadores_33]: getElectionByIdElection(MAIN_ELECTION_IDS.senadores_33)?.nombre,
  [MAIN_ELECTION_IDS.parlamento_andino]: getElectionByIdElection(MAIN_ELECTION_IDS.parlamento_andino)?.nombre,
  [MAIN_ELECTION_IDS.revocatoria]: getElectionByIconKey("revocatoria")?.nombre,
};
