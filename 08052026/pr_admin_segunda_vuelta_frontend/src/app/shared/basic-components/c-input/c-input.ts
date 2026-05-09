import { CommonModule } from '@angular/common';
import {
  Component,
  forwardRef,
  input,
  signal,
  computed,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';

type IconPosition = 'left' | 'right';
type InputType = 'text' | 'password' | 'email' | 'number' | 'search' | 'tel' | 'url';
type OnChangeFn = (value: string) => void;
type OnTouchedFn = () => void;

@Component({
  selector: 'c-input',
  standalone: true,
  imports: [CommonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './c-input.html',
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => CInput),
      multi: true,
    },
  ],
})
export class CInput implements ControlValueAccessor {
  // ✅ Inputs como signals
  readonly type = input<InputType>('text');
  readonly icon = input<string>('');
  readonly upper = input<boolean>(false);
  readonly label = input<string>('');
  readonly regex = input<string | null>(null);
  readonly required = input<boolean>(false);
  readonly minlength = input<number>(0);
  readonly maxlength = input<number>(250);
  readonly placeholder = input<string>('');
  readonly iconPosition = input<IconPosition>('left');

  // ✅ State interno con signals
  readonly value = signal<string>('');
  readonly hide = signal<boolean>(true);
  readonly disabled = signal<boolean>(false);
  readonly iconPath = 'assets/images/icons/';
  // ✅ Helpers computados
  readonly inputType = computed(() => {
    const t = this.type();
    if (t === 'password') return this.hide() ? 'password' : 'text';
    return t;
  });
  // ControlValueAccessor
  private onChange: OnChangeFn = () => {};
  private onTouched: OnTouchedFn = () => {};
  writeValue(value: string | null): void {
    this.value.set(value ?? '');
  }
  registerOnChange(fn: OnChangeFn): void {
    this.onChange = fn;
  }
  registerOnTouched(fn: OnTouchedFn): void {
    this.onTouched = fn;
  }
  setDisabledState(isDisabled: boolean): void {
    this.disabled.set(!!isDisabled);
  }
  onInput(event: Event): void {
    const el = event.target as HTMLInputElement;
    let v = el.value ?? '';
    // regex: permite solo chars válidos
    const allowed = this.regex();
    if (allowed) {
      const invalid = new RegExp(`[^${allowed}]`, 'g');
      v = v.replace(invalid, '');
    }
    // uppercase opcional
    if (this.upper()) {
      v = v.toUpperCase();
    }
    // maxlength
    const max = this.maxlength();
    if (max && v.length > max) {
      v = v.substring(0, max);
    }
    // sincroniza input visual
    if (el.value !== v) el.value = v;
    // actualiza value + form
    if (v !== this.value()) {
      this.value.set(v);
      this.onChange(v);
    }
  }
  togglePasswordVisibility(): void {
    this.hide.update(v => !v);
  }
  toggleSearch(): void {
    // términos de búsqueda (tu lógica)
  }
  markTouched(): void {
    this.onTouched();
  }
}
