import {Component} from '@angular/core';
import {HttpClient, HttpErrorResponse, HttpHeaders} from '@angular/common/http';
import Site from '../model/Site';
import {Observable} from "rxjs";
import {Url} from "../model/Url";
import {FormsModule, NgForm} from "@angular/forms";
import SiteResponse from "../model/SiteResponse";
import {KeyValuePipe, NgForOf, NgIf} from "@angular/common";

@Component({
    selector: 'app-root',
    templateUrl: './app.component.html',
    styleUrls: ['./app.component.css'],
    imports: [
        FormsModule,
        KeyValuePipe,
        NgForOf,
        NgIf
    ],
    standalone: true
})
export class AppComponent {

    constructor(
        private http: HttpClient) {
    }

    httpOptions = {
        headers: new HttpHeaders({'Content-Type': 'application/json'})
    };

    site: Site = {}
    errors: string[] = []
    loading = false

    submit(form: NgForm) {
        this.site = {}
        this.errors = []
        this.loading = true
        this.getSiteInfo({url: form.value.url})
            .subscribe({
                next: response => {
                    this.site = response.entity ?? {}
                    this.loading = false
                },
                error: (err: HttpErrorResponse) => {
                    const body = err.error as SiteResponse | null
                    this.errors = body?.errorMessage?.length ? body.errorMessage : [err.message]
                    this.loading = false
                }
            });
    }

    getSiteInfo(url: Url): Observable<SiteResponse> {
        return this.http.post<SiteResponse>('http://localhost:8080/urlContent', url, this.httpOptions)
    }

    protected readonly JSON = JSON;
}
