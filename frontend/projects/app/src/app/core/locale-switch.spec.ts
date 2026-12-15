import { stripLanguagePrefixes } from './locale-switch';

describe('stripLanguagePrefixes', () => {
  it('keeps a plain route', () => {
    expect(stripLanguagePrefixes('/invoices/7')).toBe('/invoices/7');
    expect(stripLanguagePrefixes('/')).toBe('/');
  });

  it('drops one or more leading language segments', () => {
    expect(stripLanguagePrefixes('/es/invoices')).toBe('/invoices');
    expect(stripLanguagePrefixes('/en/es/en/invoices?status=PAID')).toBe('/invoices?status=PAID');
    expect(stripLanguagePrefixes('/en')).toBe('/');
    expect(stripLanguagePrefixes('/es?x=1')).toBe('/?x=1');
  });

  it('leaves routes that merely start with the same letters', () => {
    expect(stripLanguagePrefixes('/english')).toBe('/english');
    expect(stripLanguagePrefixes('/estado')).toBe('/estado');
  });
});
