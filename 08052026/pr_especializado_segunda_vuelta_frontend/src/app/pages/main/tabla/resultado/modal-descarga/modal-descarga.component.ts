import { Component, Inject, OnInit } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import {
  IModalDescargaData,
  MODAL_MESSGAGE,
  IDownloadStatusType,
} from './modal-message';
import { TranslateModule, TranslateService } from '@ngx-translate/core';


@Component({
  selector: 'app-modal-descarga',
  templateUrl: './modal-descarga.component.html',
  imports: [TranslateModule],
})
export class ModalDescargaComponent implements OnInit {
  public defaultMessage = MODAL_MESSGAGE.init_download;
  public htmlMessage = '';
  public showAdvertencia = false;
  public translateKey = '';

  constructor(
    public dialogRef: MatDialogRef<ModalDescargaComponent>,
    @Inject(MAT_DIALOG_DATA) private readonly data: IModalDescargaData,
    private readonly translateService: TranslateService
  ) {}

  ngOnInit(): void {
    const downloadStatus: IDownloadStatusType = this.getDownloadStatus();
    this.showAdvertencia = downloadStatus === 'init_download';

    if (this.data?.message && this.data.message !== MODAL_MESSGAGE.init_download && this.data.message !== MODAL_MESSGAGE.in_progress) {
      this.htmlMessage = this.data.message;
      this.translateKey = '';
    } else {
      this.translateKey = downloadStatus === 'in_progress' ? 'ModalDescarga.MensajeEnProceso' : 'ModalDescarga.MensajeDescarga';
      this.htmlMessage = '';
    }
  }

  getDownloadStatus(): IDownloadStatusType {
    if (this.data?.status) {
      return this.data.status;
    }
    return this.data?.message === MODAL_MESSGAGE.in_progress
      ? 'in_progress'
      : 'init_download';
  }

  closeDialog() {
    this.dialogRef.close();
  }
}
