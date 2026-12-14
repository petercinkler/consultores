import { NGX_CHILE_VERSION } from './version';

describe('ngx-chile', () => {
  it('exposes its version', () => {
    expect(NGX_CHILE_VERSION).toMatch(/^\d+\.\d+\.\d+$/);
  });
});
