import { Component, inject, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { take } from 'rxjs';
import {
  DISTRITO_ELECTORAL_EXTRENGERA_ID,
  GEOGRAPHIC_SCOPE,
  GEOGRAPHIC_SCOPE_EXTRANJERA,
  ID_INICIAL_UBIGEO,
  UBIGEO_LEVELS,
} from '../../../../helpers/constantes';
import {
  getGeograpScopeByRegion,
  isSpecialElectionType,
} from '../../../../helpers/election-type.config';
import { getCurrentElectionDescriptionTitleBy } from '../../../../helpers/encrypt-storage-eleccion';
import { makeFormattedInformationForBars } from '../../../../helpers/handler-chart-data.common';
import { getFilterTypeForBackend } from '../../../../helpers/ubigeo-level.common';
import { IChartBarInfo } from '../../../../interfaces/chart-bar-info.interface';
import {
  IElectionType,
  SummaryByCandidateParams,
} from '../../../../interfaces/elections.interfaces';
import {
  FilterByLocationParams,
  FilterFunctionality,
  GenericFilterParams,
  getOptimizedObject,
  REGION_EXTRAJERO,
  REGION_PERU,
  RegionValue,
} from '../../../../interfaces/filtro-settings';
import { Resumen } from '../../../../interfaces/resumen-bean';
import {
  CandidateGeneralSummary,
  TotalsParams,
} from '../../../../interfaces/resumen-general.interfaces';
import { ElectionsService } from '../../../../services/elecciones-generales/elections.service';
import { ResumenGeneralService } from '../../../../services/elecciones-generales/resumen-general.service';
import { MenuElectionIconKeys } from '../../../../settings/icon-keys.settings';
import { RESUMEN_GENERAL_CONSTANTS } from '../../../../constants/resumen-general';
import { mapWithPoliticImage } from '../../../../helpers/get-images.helper';

@Component({
  selector: 'app-resumen-general',
  templateUrl: './resumen-general.component.html',
  standalone: false,
})
export class ResumenGeneralComponent implements OnInit {
  private readonly currentIconKey: MenuElectionIconKeys = 'presidenciales';
  private readonly electionsService = inject(ElectionsService);
  private regionValue: RegionValue = 'TODOS';
  private selectedFilterParams: FilterByLocationParams = {} as FilterByLocationParams;
  electionDescriptionTitle = getCurrentElectionDescriptionTitleBy(this.currentIconKey);
  electionType: IElectionType = {
    id: 31,
    nombre: 'Presidencia',
    orden: 31,
    icono: 'icon-ico_e_presidencial',
    idEleccion: 10,
    url: '/main/presidenciales',
  };
  resumen = {} as Resumen;
  initialUbigeo: FilterByLocationParams;
  constans = RESUMEN_GENERAL_CONSTANTS;
  candidateFirst: CandidateGeneralSummary = { ...this.constans.candidateDefault };
  candidateSecond: CandidateGeneralSummary = { ...this.constans.candidateDefault };

  constructor(
    private readonly router: Router,
    private readonly resumenGeneralService: ResumenGeneralService,
  ) {
    sessionStorage.setItem('favorito', '0');
  }

  ngOnInit(): void {
    if (!this.isSpecialElectionType()) {
      this.loadTotalsInfoByTheWorld();
      this.loadSummaryByTheWorld();
    } else {
      this.loadTotalsForElectoralDistrict();
      this.loadSummaryForElectoralDistrict();
    }
  }

  public get filterFunctionality(): FilterFunctionality {
    return this.isSpecialElectionType() ? 'only_regiones' : 'peru_intern_and_all_join';
  }

  public filterDistrictElectionChart(params: FilterByLocationParams) {
    this.selectedFilterParams = params;

    if (params.electoralDistrictId) {
      this.loadSummaryForElectoralDistrict();
      this.loadTotalsForElectoralDistrict();
    } else {
      this.loadTotalsInfoByUbigeo();
      this.loadSummaryByUbigeo();
    }
  }

  public resetInfo($event: RegionValue) {
    this.regionValue = $event;
    this.selectedFilterParams = {} as FilterByLocationParams;

    // actualizar
    if ($event == 'PERÚ' || $event == 'EXTRANJERO') {
      this.loadTotalsInfoByRegion();
      this.loadSummaryByRegion();
    } else {
      this.loadTotalsInfoByTheWorld();
      this.loadSummaryByTheWorld();
    }
  }

  public verDetalle(): void {
    this.router.navigate([this.electionType.url]);
  }

  public regionChanged($event: RegionValue) {
    this.regionValue = $event;
    this.selectedFilterParams = {} as FilterByLocationParams;

    if ($event == REGION_PERU || $event == REGION_EXTRAJERO) {
      this.loadTotalsInfoByRegion();
      this.loadSummaryByRegion();
    } else {
      this.loadTotalsInfoByTheWorld();
      this.loadSummaryByTheWorld();
    }
  }

  public applyFiltersEvent(params: GenericFilterParams) {
    const params1 = getOptimizedObject<TotalsParams>({
      idEleccion: this.electionType.idEleccion,
      tipoFiltro: params.tipoFiltro,
      idAmbitoGeografico: params.idAmbitoGeografico,
      idDistritoElectoral: params.electoralDistrictId,
      idUbigeoDepartamento: params.ubigeoNivel1,
      idUbigeoProvincia: params.ubigeoNivel2,
      idUbigeoDistrito: params.ubigeoNivel3,
    } as TotalsParams);
    this.loadTotalsInfoForSummary(params1);

    const params2 = getOptimizedObject<SummaryByCandidateParams>({
      idEleccion: this.electionType.idEleccion,
      tipoFiltro: params.tipoFiltro,
      idAmbitoGeografico: params.idAmbitoGeografico,
      idDistritoElectoral: params.electoralDistrictId,
      idUbigeoDepartamento: params.ubigeoNivel1,
      idUbigeoProvincia: params.ubigeoNivel2,
      idUbigeoDistrito: params.ubigeoNivel3,
    } as SummaryByCandidateParams);
    this.loadSummary(params2);

    if (params.idAmbitoGeografico) {
      this.regionValue = params.idAmbitoGeografico == 1 ? 'PERÚ' : 'EXTRANJERO';
    } else {
      this.regionValue = 'TODOS';
    }
    this.selectedFilterParams = {
      region: params.idAmbitoGeografico,
      departmentUbigeoId: params.ubigeoNivel1,
      provinceUbigeoId: params.ubigeoNivel2,
      districtUbigeoId: params.ubigeoNivel3,
      electoralDistrictId: params.electoralDistrictId,
    };
    this.selectedFilterParams = getOptimizedObject<FilterByLocationParams>(
      this.selectedFilterParams,
    );
  }

  private isSpecialElectionType(): boolean {
    return isSpecialElectionType(this.electionType?.idEleccion);
  }

  private loadSummaryByTheWorld() {
    const currentParams = {
      idEleccion: this.electionType?.idEleccion,
      tipoFiltro: UBIGEO_LEVELS.ELECTION,
    } as SummaryByCandidateParams;
    this.loadSummary(currentParams);
  }

  private loadSummaryByRegion() {
    const currentParams = {
      idEleccion: this.electionType?.idEleccion,
      tipoFiltro: UBIGEO_LEVELS.ALL_LABEL,
      idAmbitoGeografico: getGeograpScopeByRegion(this.regionValue),
    } as SummaryByCandidateParams;
    this.loadSummary(currentParams);
  }

  private loadSummaryByUbigeo() {
    const currentParams = {
      idEleccion: this.electionType?.idEleccion,
      idAmbitoGeografico: getGeograpScopeByRegion(this.regionValue),
      idUbigeoDepartamento: this.selectedFilterParams.departmentUbigeoId,
      idUbigeoDistrito: this.selectedFilterParams.districtUbigeoId,
      idUbigeoProvincia: this.selectedFilterParams.provinceUbigeoId,
      tipoFiltro: getFilterTypeForBackend(this.selectedFilterParams),
    } as SummaryByCandidateParams;
    this.loadSummary(currentParams);
  }

  private loadSummaryForElectoralDistrict() {
    const id = Number(this.selectedFilterParams.electoralDistrictId);
    const currentParams = {
      idAmbitoGeografico:
        id == DISTRITO_ELECTORAL_EXTRENGERA_ID ? GEOGRAPHIC_SCOPE_EXTRANJERA : GEOGRAPHIC_SCOPE,
      idEleccion: this.electionType?.idEleccion,
      tipoFiltro: UBIGEO_LEVELS.DISTRITO_ELECTORAL,
      idDistritoElectoral:
        Number(this.selectedFilterParams.electoralDistrictId) || ID_INICIAL_UBIGEO.ID_DISTRITO_LIMA,
    } as SummaryByCandidateParams;
    this.loadSummary(currentParams);
  }

  private loadSummary(params: SummaryByCandidateParams) {
    this.electionsService
      .getSummaryByCandidates$(params)
      .pipe(take(1))
      .subscribe((response) => {
        if (response.success) {
          const [candidateFirst, candidateSecond] = mapWithPoliticImage(response.data).sort(
            (a, b) => b.totalVotosValidos - a.totalVotosValidos,
          ) as CandidateGeneralSummary[];
          this.candidateFirst = candidateFirst;
          this.candidateSecond = candidateSecond;
        } else {
          console.error('loadSummaryByCandidatesForDistrict');
        }
      });
  }

  private loadTotalsInfoByTheWorld() {
    const totalParams = {
      idEleccion: this.electionType.idEleccion,
      tipoFiltro: UBIGEO_LEVELS.ELECTION,
    } as TotalsParams;
    this.loadTotalsInfoForSummary(totalParams);
  }

  private loadTotalsInfoByRegion() {
    const totalParams = {
      idAmbitoGeografico: getGeograpScopeByRegion(this.regionValue),
      idEleccion: this.electionType.idEleccion,
      tipoFiltro: getFilterTypeForBackend(),
    } as TotalsParams;
    this.loadTotalsInfoForSummary(totalParams);
  }

  private loadTotalsInfoByUbigeo() {
    const totalParams = {
      idAmbitoGeografico: getGeograpScopeByRegion(this.regionValue),
      idEleccion: this.electionType.idEleccion,
      tipoFiltro: getFilterTypeForBackend(this.selectedFilterParams),
      idUbigeoDepartamento: this.selectedFilterParams.departmentUbigeoId,
      idUbigeoDistrito: this.selectedFilterParams.districtUbigeoId,
      idUbigeoProvincia: this.selectedFilterParams.provinceUbigeoId,
    } as TotalsParams;
    this.loadTotalsInfoForSummary(totalParams);
  }

  private loadTotalsForElectoralDistrict() {
    const id = Number(this.selectedFilterParams.electoralDistrictId);
    const totalParams = {
      idAmbitoGeografico:
        id == DISTRITO_ELECTORAL_EXTRENGERA_ID ? GEOGRAPHIC_SCOPE_EXTRANJERA : GEOGRAPHIC_SCOPE,
      idEleccion: this.electionType?.idEleccion,
      tipoFiltro: UBIGEO_LEVELS.DISTRITO_ELECTORAL,
      idDistritoElectoral:
        Number(this.selectedFilterParams.electoralDistrictId) || ID_INICIAL_UBIGEO.ID_DISTRITO_LIMA,
    } as TotalsParams;
    this.loadTotalsInfoForSummary(totalParams);
  }

  private loadTotalsInfoForSummary(params: TotalsParams) {
    this.resumenGeneralService
      .getTotals$(params)
      .pipe(take(1))
      .subscribe((response) => {
        if (response.success) {
          this.resumen = this.resumenGeneralService.getFormattedSummary(response.data);
        } else {
          console.error('loadPresidentialElectionInfo error');
        }
      });
  }
}
