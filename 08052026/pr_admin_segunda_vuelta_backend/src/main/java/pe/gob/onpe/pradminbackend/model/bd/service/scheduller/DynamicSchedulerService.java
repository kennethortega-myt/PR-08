package pe.gob.onpe.pradminbackend.model.bd.service.scheduller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pe.gob.onpe.pradminbackend.model.bd.documents.secondary.TabReporteAutomatico;
import pe.gob.onpe.pradminbackend.model.bd.service.reportes.ReporteCronService;

@Service
@Slf4j
@RequiredArgsConstructor
public class DynamicSchedulerService {

    private final ReporteCronService reporteCronService;

    public void executeTask(TabReporteAutomatico taskConfig) {

        if (taskConfig.getTipoGeneracionReporte() == 1) { //reporte por tiempo
            if (validarEjecucionReporte(taskConfig)) {
                log.info("Ejecutando tarea por cron: " + taskConfig.getEleccion());
                reporteCronService.generarReporteProgramado(taskConfig.getId());
            }
        } else if (taskConfig.getTipoGeneracionReporte() == 2) { //reporte por porcentaje
            if (validarEjecucionReporte(taskConfig)) {
                log.info("Ejecutando tarea por porcentaje: " + taskConfig.getEleccion());
                reporteCronService.generarReporteProgramado(taskConfig.getId());
            }
        }
    }

    private boolean validarEjecucionReporte(TabReporteAutomatico taskConfig) {
        Integer electionType = taskConfig.getEleccionId();
        boolean typeElectionPermitted = false;

        if (electionType == 10 || electionType == 13 || electionType == 12 || electionType == 14 || electionType == 15) {
            typeElectionPermitted = true;
        } else  {
            log.info("Reporte no mapeado para su ejecución: " + electionType);
        }

        log.info("typeElectionPermitted : " + typeElectionPermitted + ", eleccion : " + taskConfig.getEleccion());
        return typeElectionPermitted;
    }

}
