import { Directive, HostListener, Input, OnInit, OnChanges, SimpleChanges, ElementRef } from '@angular/core';

@Directive({
  selector: '[appRegularexp]'
})
export class RegularexpDirective implements OnInit, OnChanges {

  @Input('appRegularexp') regexPattern!: string;

  private regex!: RegExp;

  ngOnInit() {
    this.regex = new RegExp(this.regexPattern);
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes['regexPattern']) {
      this.regex = new RegExp(this.regexPattern);
    }
  }
  @HostListener('keypress', ['$event']) onKeyPress(event: KeyboardEvent) {
    const inputChar = event.key;
    if (!this.regex.test(inputChar)) {
      event.preventDefault();
    }
  }

  @HostListener('input', ['$event']) onInput(event: Event) {
    const inputElement = event.target as HTMLInputElement;
    const inputValue = inputElement.value;

    if (!this.regex.test(inputValue[inputValue.length - 1])) {
      inputElement.value = inputValue.slice(0, -1);
      event.preventDefault();
    }    
  }
  
  constructor(private readonly element: ElementRef) { }
}
