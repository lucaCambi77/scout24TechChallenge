import {ComponentFixture, TestBed} from '@angular/core/testing';
import {provideHttpClient} from '@angular/common/http';
import {HttpTestingController, provideHttpClientTesting} from '@angular/common/http/testing';
import {provideZonelessChangeDetection} from '@angular/core';
import {API_URL, AppComponent} from './app.component';
import SiteResponse from '../model/SiteResponse';

describe('AppComponent', () => {
    let fixture: ComponentFixture<AppComponent>;
    let http: HttpTestingController;
    let page: HTMLElement;

    beforeEach(async () => {
        TestBed.configureTestingModule({
            imports: [AppComponent],
            providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()]
        });
        fixture = TestBed.createComponent(AppComponent);
        http = TestBed.inject(HttpTestingController);
        page = fixture.nativeElement;
        await fixture.whenStable();
    });

    afterEach(() => http.verify());

    async function submit(url: string) {
        const input = page.querySelector<HTMLInputElement>('input[name=url]')!;
        input.value = url;
        input.dispatchEvent(new Event('input'));
        await fixture.whenStable();
        page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
        await fixture.whenStable();
    }

    const text = (selector: string) =>
        Array.from(page.querySelectorAll(selector)).map(el => el.textContent!.trim());

    const button = () => page.querySelector<HTMLButtonElement>('button[type=submit]')!;

    const site: SiteResponse = {
        success: true,
        entity: {
            version: '<!doctype html>',
            title: 'Example',
            headingTags: {h1: 2, h2: 1},
            hasLoginForm: true,
            internalLinks: 3,
            externalLinks: 1,
            hyperLinksMap: {'https://example.com/a': 200, 'https://example.com/b': 404}
        }
    };

    it('starts with empty results and no messages', () => {
        expect(text('#urlContentTable tbody td').every(cell => cell === '')).toBe(true);
        expect(page.querySelectorAll('#hyperLinksTable tbody tr').length).toBe(0);
        expect(page.querySelector('.alert')).toBeNull();
        expect(page.querySelector('.loading')).toBeNull();
        expect(button().disabled).toBe(false);
    });

    it('posts the url and shows the analysed page', async () => {
        await submit('https://example.com');

        const request = http.expectOne(API_URL);
        expect(request.request.method).toBe('POST');
        expect(request.request.body).toEqual({url: 'https://example.com'});

        request.flush(site);
        await fixture.whenStable();

        expect(text('.heading')).toEqual(['h1: 2', 'h2: 1']);
        const cells = text('#urlContentTable tbody td');
        expect([cells[0], cells[1], cells[3], cells[4], cells[5]])
            .toEqual(['<!doctype html>', 'Example', '3', '1', 'true']);
        expect(text('#hyperLinksTable tbody td')).toEqual(
            ['https://example.com/a', '200', 'https://example.com/b', '404']);
    });

    it('shows a loading message and disables submit while waiting', async () => {
        await submit('https://example.com');

        expect(page.querySelector('.loading')).not.toBeNull();
        expect(button().disabled).toBe(true);

        http.expectOne(API_URL).flush(site);
        await fixture.whenStable();

        expect(page.querySelector('.loading')).toBeNull();
        expect(button().disabled).toBe(false);
    });

    it('shows the error messages returned by the backend', async () => {
        await submit('not a url');

        http.expectOne(API_URL).flush(
            {success: false, errorMessage: ['Not a valid Url']},
            {status: 400, statusText: 'Bad Request'});
        await fixture.whenStable();

        expect(text('.alert div')).toEqual(['Not a valid Url']);
        expect(page.querySelector('.loading')).toBeNull();
        expect(button().disabled).toBe(false);
    });

    it('falls back to the http error when the backend sends no messages', async () => {
        await submit('https://example.com');

        http.expectOne(API_URL).error(new ProgressEvent('error'), {status: 0, statusText: 'Unknown Error'});
        await fixture.whenStable();

        expect(text('.alert div')).toHaveLength(1);
        expect(text('.alert div')[0]).toContain(API_URL);
    });

    it('clears the previous result and errors on a new submit', async () => {
        await submit('https://example.com');
        http.expectOne(API_URL).flush(site);
        await fixture.whenStable();

        await submit('https://other.com');
        expect(text('#urlContentTable tbody td')[1]).toBe('');
        expect(page.querySelectorAll('#hyperLinksTable tbody tr').length).toBe(0);
        http.expectOne(API_URL).flush(
            {success: false, errorMessage: ['boom']}, {status: 502, statusText: 'Bad Gateway'});
        await fixture.whenStable();
        expect(text('.alert div')).toEqual(['boom']);

        await submit('https://example.com');
        expect(page.querySelector('.alert')).toBeNull();
        http.expectOne(API_URL).flush(site);
        await fixture.whenStable();
    });

    it('treats a response without entity as an empty result', async () => {
        await submit('https://example.com');
        http.expectOne(API_URL).flush({success: true});
        await fixture.whenStable();

        expect(fixture.componentInstance.site()).toEqual({});
        expect(page.querySelector('.alert')).toBeNull();
    });
});
