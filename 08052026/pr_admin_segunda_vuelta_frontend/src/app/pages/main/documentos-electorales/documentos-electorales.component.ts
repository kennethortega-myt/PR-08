import { Component, inject, OnInit } from '@angular/core';
import { CInput } from '../../../shared/basic-components/c-input/c-input';
import { CSelect, CSelectOption } from '../../../shared/basic-components/c-select/c-select';
import { ListarEleccionesResumenGeneralInput } from '../../../interfaces/input/resumen-general/listar-elecciones-resumen-general-input';
import { ResumenGeneralApiService } from '../../../services/resumen-general-api.service';
import { take } from 'rxjs';
import { TipoEleccion } from '../../../interfaces/output/tipo-eleccion.model';
import { EnumTipoFiltro } from '../../../helpers/enums';
import { openDialogMensaje } from '../../../utils/funciones';
import { MatDialog } from '@angular/material/dialog';
import { Constantes } from '../../../helpers/constantes';
import { RegularexpDirective } from "../../../directives/regularexp.directive";

@Component({
  selector: 'app-documentos-electorales',
  imports: [
    CInput, CSelect,
    RegularexpDirective
],
  templateUrl: './documentos-electorales.component.html'
})
export class DocumentosElectoralesComponent implements OnInit {

  private readonly resumenService = inject(ResumenGeneralApiService);
  listaEleccion: TipoEleccion[] = [];
  idProceso = 12;
  optionsEleccion: CSelectOption[] = [];
  regexNumber= Constantes.REGEX_NUMBER;  
  protected allowedKeysNumero: string = Constantes.ALLOWED_KEYS_NUMBER

  constructor(public dialog: MatDialog) { }

  ngOnInit(): void {
    this.loadProcesoActivo();
  }

  listarOpciones(): void {
    const input: ListarEleccionesResumenGeneralInput = {
      activo: 1,
      idProceso: this.idProceso,
      tipoFiltro: EnumTipoFiltro.ELECCION,
    };

    this.resumenService
      .listarEleccionesParaConfigurarReporte(input)
      .pipe(take(1))
      .subscribe({
        next: (resp) => {
          if (resp.success) {
            this.listaEleccion = resp.data ?? [];
            this.optionsEleccion = [
            { value: null, label: 'SELECCIONE' },
            ...this.listaEleccion.map(eleccion => ({
              value: eleccion.value,
              label: eleccion.text || ''
            }))
          ];
          }
        },
        error: () => {
          openDialogMensaje(this.dialog, 'Error al listar las elecciones', 2);
        }
      });
  }
  
  private loadProcesoActivo(): void {
    this.resumenService
      .getProcesoElectoralActivo$()
      .pipe(take(1))
      .subscribe({
        next: (resp) => {
          if (!resp.success) return;

          const { id } = resp.data!;
          this.idProceso = id;
          this.listarOpciones();
        },
        error: () => {
          openDialogMensaje(this.dialog, 'Error al cargar el proceso activo', 2);
        }
      });
  }

}
