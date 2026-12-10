import 'reflect-metadata';
import { describe, it, expect, vi } from 'vitest';
import type { ConfigService } from '@nestjs/config';
import type { Request, Response } from 'express';
import { AuthController } from './auth.controller.js';
import type { AuthService } from './auth.service.js';

describe('Google callback without frontend', () => {
  function fixture() {
    const service = { finishGoogle: vi.fn().mockResolvedValue('verified-ticket') };
    const response = {
      setHeader: vi.fn(), clearCookie: vi.fn(), redirect: vi.fn(),
      status: vi.fn(), json: vi.fn(),
    };
    response.status.mockReturnValue(response);
    const controller = new AuthController(service as unknown as AuthService, {} as ConfigService);
    const request = { headers: { cookie: 'secureshop_google_state=abcdef-1234' } } as Request;
    return { service, response, controller, request };
  }
  it('returns the verified ticket as JSON without redirecting to a UI', async () => {
    const f = fixture();
    await f.controller.googleCallback('abcdef-1234', 'oauth-code', f.request, f.response as unknown as Response);
    expect(f.service.finishGoogle).toHaveBeenCalledWith('abcdef-1234', 'oauth-code');
    expect(f.response.json).toHaveBeenCalledWith({ googleTicket: 'verified-ticket' });
    expect(f.response.redirect).not.toHaveBeenCalled();
    expect(f.response.setHeader).toHaveBeenCalledWith('Cache-Control', 'no-store');
    expect(f.response.clearCookie).toHaveBeenCalled();
  });
  it('rejects mismatched state without exchanging an authorization code', async () => {
    const f = fixture();
    await f.controller.googleCallback('another-state', 'oauth-code', f.request, f.response as unknown as Response);
    expect(f.service.finishGoogle).not.toHaveBeenCalled();
    expect(f.response.status).toHaveBeenCalledWith(401);
    expect(f.response.json).toHaveBeenCalledWith({ message: expect.any(String) });
    expect(f.response.redirect).not.toHaveBeenCalled();
  });
  it('returns JSON 401 when identity verification fails', async () => {
    const f = fixture(); f.service.finishGoogle.mockRejectedValue(new Error('private-provider-details'));
    await f.controller.googleCallback('abcdef-1234', 'oauth-code', f.request, f.response as unknown as Response);
    expect(f.response.status).toHaveBeenCalledWith(401);
    expect(JSON.stringify(f.response.json.mock.calls)).not.toContain('private-provider-details');
    expect(f.response.redirect).not.toHaveBeenCalled();
  });
});
