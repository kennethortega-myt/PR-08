import { Component, input, ViewEncapsulation } from '@angular/core';

@Component({
  selector: 'onpe-card-candidate',
  templateUrl: './card-candidate.component.html',
  styleUrl: './card-candidate.component.scss',
  standalone: false,
  encapsulation: ViewEncapsulation.None,
})
export class CardCandidateComponent {
  position = input<number>(0);
  candidateName = input<string>('');
  candidateImage = input<string>('');
  organizationName = input<string>('');
  organizationImage = input<string>('');
  votesValidPercentage = input<string>('');
  votesEmittedPercentage = input<string>('');
  votesNumber = input<string>('');
}
