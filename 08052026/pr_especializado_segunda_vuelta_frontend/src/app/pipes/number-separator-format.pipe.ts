import { Pipe, PipeTransform } from '@angular/core';
import { formatNumberWithApostrophe } from '../helpers/funciones';

@Pipe({
  name: 'numberFormatSeparator'
})
export class NumberFormatSeparator implements PipeTransform {
  
  transform(numberValue: number | null | undefined): string {
    return formatNumberWithApostrophe(numberValue);
  }
}