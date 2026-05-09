import { CommonModule } from '@angular/common';
import {
  Component,
  forwardRef,
  input,
  output,
  signal,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatIconModule } from '@angular/material/icon';

export type CSelectOption<T = string | number | null> = { value: T; label: string; icon?: string };
type SelectValue = string | number | null;
type OnChangeFn = (value: SelectValue) => void;
type OnTouchedFn = () => void;

@Component({
  selector: 'c-select',
  standalone: true,
  imports: [CommonModule, MatFormFieldModule, MatSelectModule, MatIconModule],
  templateUrl: './c-select.html',
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => CSelect),
      multi: true,
    },
  ],
})
export class CSelect implements ControlValueAccessor {
  // ✅ Inputs como signals
  readonly placeholder = input<string>('');
  readonly label = input<string>('');
  readonly icon = input<string>('');
  readonly isRequired = input<boolean>(false);
  readonly disabled = input<boolean>(false);
  readonly submited = input<boolean>(false);
  readonly options = input<CSelectOption[]>([]);
  // ✅ Modelo interno como signal
  readonly model = signal<SelectValue>(null);
  // ✅ Output signal (Angular 17+)
  readonly modelChange = output<SelectValue>();
  // ControlValueAccessor
  private onChange: OnChangeFn = () => {};
  private onTouched: OnTouchedFn = () => {};

  writeValue(value: SelectValue): void {
    this.model.set(value);
  }
  registerOnChange(fn: OnChangeFn): void {
    this.onChange = fn;
  }
  registerOnTouched(fn: OnTouchedFn): void {
    this.onTouched = fn;
  }
  setDisabledState(_isDisabled: boolean): void {
    // como disabled es input, no lo mutamos; respetamos el input.
  }
  onSelectionChange(value: SelectValue): void {
    this.model.set(value);
    this.modelChange.emit(value);
    this.onChange(value);
    this.onTouched();
  }
}
