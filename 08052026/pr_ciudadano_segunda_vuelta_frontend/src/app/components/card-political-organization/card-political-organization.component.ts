import { Component, input, ViewEncapsulation } from '@angular/core';

@Component({
  selector: 'onpe-card-political-organization',
  templateUrl: './card-political-organization.component.html',
  styleUrl: './card-political-organization.component.scss',
  standalone: false,
  encapsulation: ViewEncapsulation.None,
  host: { class: 'card-politico' },
})
export class CardPoliticalOrganizationComponent {
  politicalOrganizationName = input<string>('');
  politicalOrganizationImage = input<string>('');
  candidateName = input<string>('');
  candidateImage = input<string>('');
  votesNumber = input<string>('');
}
