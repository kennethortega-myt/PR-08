import { MatDialog, MatDialogRef } from "@angular/material/dialog";
import { DialogComponent } from "../components/dialog/dialog/dialog.component";
import { convertTo24Hour } from "../helpers/horas.helper";
import dayjs from "dayjs";

const DIALOG_CONFIG = {
  width: '20%',
  minWidth: '320px',
  maxWidth: '100%'
};

export function openDialogMensaje(
  dialog: MatDialog, 
  mensajeError: string, 
  tipo: number = 0
): MatDialogRef<DialogComponent> {
  
  return dialog.open(DialogComponent, {
    ...DIALOG_CONFIG,
    data: { mensaje: mensajeError, tipo },
  });
  
}


export function validarFechaLimite(
  fecha: any, hora: string, fechaReferencia: string) : 
  { esValida: boolean; mensaje?: string } {
  const horaStr = convertTo24Hour(hora ?? '');
  const [horas, minutos] = horaStr.split(':');

  const fechaHoraConfig = dayjs(fecha)
    .hour(parseInt(horas))
    .minute(parseInt(minutos))
    .second(0);

  const fechaHoraProceso = dayjs(fechaReferencia)
    .hour(17)
    .minute(0)
    .second(0)
    .millisecond(0);

  const fechaLimite = fechaHoraProceso.subtract(2, 'month');
  
  if (fechaHoraConfig.isBefore(fechaLimite)) {
    return {
      esValida: false,
      mensaje: `La fecha y hora seleccionadas deben ser iguales o posteriores al 
      ${fechaLimite.format('DD/MM/YYYY hh:mm a')}.`
    };
  }
  
  return { esValida: true };
}