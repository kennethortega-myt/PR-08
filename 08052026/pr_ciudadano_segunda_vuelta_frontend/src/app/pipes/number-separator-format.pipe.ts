import { Pipe, PipeTransform } from '@angular/core';
import { formatNumberWithApostrophe } from '../utils/funciones';

@Pipe({
  name: 'numberFormatSeparator',
  standalone: false
})
export class NumberFormatSeparator implements PipeTransform {
  
  transform(numberValue: number | null | undefined): string {
    return formatNumberWithApostrophe(numberValue);
  }
}