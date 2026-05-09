import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, Subject } from 'rxjs';
import { environment } from '../../environments/environment';
import { DataLoginStore } from '../states/data-login.store';
import { GenericResponse } from './common/response.common';
import { MatDialog } from '@angular/material/dialog';
import { MatBottomSheet } from '@angular/material/bottom-sheet';
import { OverlayContainer } from '@angular/cdk/overlay';

@Injectable({
  providedIn: 'root'
})
export class UsuarioApiService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly baseUrl = environment.apiUrl;
  private readonly dataLoginStore = inject(DataLoginStore);
  private readonly logoutSubject = new Subject<void>();
  public readonly onLogout$: Observable<void> = this.logoutSubject.asObservable();
  private readonly dialog = inject(MatDialog);
  private readonly bottomSheet = inject(MatBottomSheet);
  private readonly overlayContainer = inject(OverlayContainer);

  cerrarSesion(): void {
    this.postCloseSession().subscribe({
      next: () => this.clearDataAndNavigateToLogin(),
      error: () => this.clearDataAndNavigateToLogin()
    });
  }

  private postCloseSession(): Observable<GenericResponse> {
    return this.http.post<GenericResponse>(`${this.baseUrl}/cerrar-sesion`, {});
  }

  private clearDataAndNavigateToLogin(): void {
    // Cerrar dialogs
    this.dialog.closeAll();
    // Cerrar bottom sheets
    this.bottomSheet.dismiss();
    // Limpiar overlays colgados
    const container = this.overlayContainer.getContainerElement();
    container.innerHTML = '';
    this.logoutSubject.next();
    this.dataLoginStore.clearDataLogin();
    this.router.navigate(['/']);
  }
}
