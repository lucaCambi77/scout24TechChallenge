import {Component, inject, signal} from '@angular/core';
import {HttpClient, HttpErrorResponse} from '@angular/common/http';
import {KeyValuePipe} from '@angular/common';
import {FormsModule, NgForm} from '@angular/forms';
import {Observable} from 'rxjs';
import Site from '../model/Site';
import SiteResponse from '../model/SiteResponse';
import {Url} from '../model/Url';

export const API_URL = 'http://localhost:8080/urlContent';

@Component({
    selector: 'app-root',
    templateUrl: './app.component.html',
    styleUrl: './app.component.css',
    imports: [FormsModule, KeyValuePipe]
})
export class AppComponent {

    private readonly http = inject(HttpClient);

    readonly site = signal<Site>({});
    readonly errors = signal<string[]>([]);
    readonly loading = signal(false);

    submit(form: NgForm) {
        this.site.set({});
        this.errors.set([]);
        this.loading.set(true);
        this.getSiteInfo({url: form.value.url})
            .subscribe({
                next: response => {
                    this.site.set(response.entity ?? {});
                    this.loading.set(false);
                },
                error: (err: HttpErrorResponse) => {
                    const body = err.error as SiteResponse | null;
                    this.errors.set(body?.errorMessage?.length ? body.errorMessage : [err.message]);
                    this.loading.set(false);
                }
            });
    }

    getSiteInfo(url: Url): Observable<SiteResponse> {
        return this.http.post<SiteResponse>(API_URL, url);
    }
}
