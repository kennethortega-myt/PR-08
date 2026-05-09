import { CommonModule } from '@angular/common';
import { NgModule } from '@angular/core';
import { PorcentajeFormatPipe } from './porcentaje-format.pipe';
import { HourFormatPipe } from './hour-format.pipe';
import { NumberFormatSeparator } from './number-separator-format.pipe';

@NgModule({
  declarations: [PorcentajeFormatPipe, HourFormatPipe,NumberFormatSeparator],
  imports: [CommonModule],
  exports: [PorcentajeFormatPipe, HourFormatPipe,NumberFormatSeparator]
})
export class PipesModule {}
