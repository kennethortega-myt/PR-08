import { Component, input, ViewEncapsulation } from '@angular/core';

@Component({
  selector: 'onpe-voting-line',
  templateUrl: './voting-line.component.html',
  styleUrl: './voting-line.component.scss',
  standalone: false,
  encapsulation: ViewEncapsulation.None,
  host: { class: 'tarjeta-resumen' },
})
export class VotingLineComponent {
  title = input<string>('');
  votesValidPercentage = input<string>('');
  votesEmittedPercentage = input<string>('');
  votesNumber = input<string>('');
  isTotalVotes = input<boolean>(false);
  votesValidNumber = input<string>('');
  votesEmittedNumber = input<string>('');
}
