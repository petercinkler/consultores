import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';

describe('App shell', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  it('renders a skip link that targets the main landmark', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    http.expectOne('/api/v1/meta').flush({}, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    const skip = root.querySelector<HTMLAnchorElement>('a.skip-link');
    expect(skip?.getAttribute('href')).toBe('#main');
    expect(root.querySelector('main#main')).not.toBeNull();
  });

  it('shows the API version in the footer once metadata loads', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    http.expectOne('/api/v1/meta').flush({
      name: 'consultores-api',
      version: '1.2.3',
      environment: 'test',
      locales: ['es-CL', 'en'],
      currency: 'CLP',
    });
    await fixture.whenStable();
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('.api-status')?.textContent,
    ).toContain('API 1.2.3');
  });
});
