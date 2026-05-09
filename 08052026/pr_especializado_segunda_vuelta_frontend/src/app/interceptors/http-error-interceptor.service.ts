import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandler,
  HttpInterceptor,
  HttpRequest,
} from '@angular/common/http';
import { Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { CODE_ERROR_403 } from '../helpers/constantes';
import { UsuarioApiService } from '../services/usuario-api.service';
import { LoadingService } from '../components/loading/loading.service';

@Injectable()
export class HttpErrorInterceptorService implements HttpInterceptor {
  constructor(
    private readonly usuarioService : UsuarioApiService,
    private readonly loadingService : LoadingService) {}

  intercept(
    req: HttpRequest<any>,
    next: HttpHandler
  ): Observable<HttpEvent<any>> {
    return next.handle(req).pipe(
      catchError((error: HttpErrorResponse) => {
        if(error.status == CODE_ERROR_403){
          this.usuarioService.cerrarSesion();
          this.loadingService.hide();
        }
        return throwError(() => error);
      })
    );
  }
}
