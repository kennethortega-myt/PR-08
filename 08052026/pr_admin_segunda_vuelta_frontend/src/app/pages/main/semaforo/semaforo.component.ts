import { Component, inject, OnDestroy, OnInit } from '@angular/core';

import { ArchivoService } from '../../../services/archivo.service';
import { ReportesService } from '../../../services/reportes.service';
import { EstadoSemaforo, SemaforoItem } from '../../../interfaces/semaforo.interface';
import { LoadingService } from '../../../services/loading.service';
import { finalize, Subject, takeUntil, timer } from 'rxjs';

@Component({
  selector: 'app-semaforo',
  templateUrl: './semaforo.component.html',
  styleUrls: ['./semaforo.component.scss']
})
export class SemaforoComponent implements OnInit, OnDestroy {

  private readonly archivoService = inject(ArchivoService);
  private readonly reporteService = inject(ReportesService);
  private destroy$ = new Subject<void>();
  
  semaforos: SemaforoItem[] = [];
  
  constructor(private loadingService: LoadingService) {
    this.semaforos = [
      {
        key: 'db',
        label: 'Conexión a la base de datos',
        estado: 'ESPERA',
        validar: () => this.reporteService.validarServicioDB(),
      },
      {
        key: 'rabbit',
        label: 'Conexión al gestor de colas',
        estado: 'ESPERA',
        validar: () => this.reporteService.validarServicioRabbitmq(),
      },
      {
        key: 'fileserver',
        label: 'Conexión al repositorio de archivos',
        estado: 'ESPERA',
        validar: () => this.archivoService.validarServicioFileserver(),
      },
    ];
  }

  ngOnInit(): void {
    this.activarLoader();
  }

  activarLoader() {
    this.loadingService.startRequest();
    
    timer(500).pipe(
      takeUntil(this.destroy$),
      finalize(() => this.loadingService.endRequest())
    ).subscribe();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }


  validar(item: SemaforoItem): void {
    item.estado = 'ESPERA';

    item.validar().subscribe({
      next: (result) => {
        if (result.success) {
          item.estado = result.data.estado ? 'OK' : 'ERROR';
        } else {
          item.estado = 'ERROR';
        }
      },
      error: () => {
        item.estado = 'ERROR';
      },
    });
  }

  getIcono(estado: EstadoSemaforo): string {
    const iconos: Record<EstadoSemaforo, string> = {
      ESPERA: 'assets/icons/iconEspera.svg',
      OK: 'assets/icons/iconCheckVerde.svg',
      ERROR: 'assets/icons/iconX.svg',
    };
    return iconos[estado];
  }
}
