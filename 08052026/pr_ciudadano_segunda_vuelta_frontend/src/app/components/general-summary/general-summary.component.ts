import { Component, input, ViewEncapsulation } from '@angular/core';
import { CandidateGeneralSummary } from '../../interfaces/resumen-general.interfaces';

@Component({
  selector: 'onpe-general-summary',
  templateUrl: './general-summary.component.html',
  styleUrl: './general-summary.component.scss',
  standalone: false,
  encapsulation: ViewEncapsulation.None,

})
export class GeneralSummaryComponent {
  candidateFirst = input.required<CandidateGeneralSummary>();
  candidateSecond = input.required<CandidateGeneralSummary>();
}
