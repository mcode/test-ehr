#!/usr/bin/env python3
"""Check the local Keycloak image with disposable REMS Compose settings."""

import json
import subprocess
import sys
import time
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from uuid import uuid4


def docker(*args):
    return subprocess.check_output(['docker', *args], text=True).strip()


def request(url, form=None, token=None):
    headers = {'Authorization': f'Bearer {token}'} if token is not None else {}
    data = urlencode(form).encode() if form is not None else None
    return urlopen(Request(url, data=data, headers=headers), timeout=90)


def get_json(url, form=None, token=None):
    with request(url, form, token) as response:
        return json.load(response)


def wait_for_realm(container, realm):
    for _ in range(260):
        state = docker('inspect', '--format', '{{.State.Status}} {{.State.Health.Status}}', container)
        if state.startswith(('exited', 'dead')):
            raise RuntimeError('Keycloak exited before the realm was ready')
        if state == 'running healthy':
            try:
                discovery = get_json(f'{realm}/.well-known/openid-configuration')
                assert discovery['issuer'] == realm
                return discovery
            except OSError:
                pass
        time.sleep(3)
    raise RuntimeError('Timed out waiting for container health and realm discovery')


def check_authentication(discovery):
    client = 'app-login'
    endpoint = discovery['token_endpoint']
    keys = get_json(discovery['jwks_uri'])
    assert any(key.get('use') == 'sig' for key in keys['keys'])

    # These are the seeded development account credentials documented in rems-setup.
    tokens = get_json(endpoint, {
        'grant_type': 'password', 'client_id': client, 'username': 'janedoe',
        'password': 'jane', 'scope': 'openid',
    })
    profile = get_json(discovery['userinfo_endpoint'], token=tokens['access_token'])
    assert profile['preferred_username'] == 'janedoe'
    refreshed = get_json(endpoint, {
        'grant_type': 'refresh_token', 'client_id': client, 'refresh_token': tokens['refresh_token'],
    })
    assert refreshed['access_token'] and refreshed['refresh_token']
    print('Seeded user login, JWKS, userinfo, and token refresh passed', flush=True)

    query = urlencode({'id_token_hint': refreshed.get('id_token') or tokens['id_token']})
    with request(f"{discovery['end_session_endpoint']}?{query}") as response:
        assert response.status == 200
    try:
        get_json(endpoint, {
            'grant_type': 'refresh_token', 'client_id': client, 'refresh_token': refreshed['refresh_token'],
        })
    except HTTPError as error:
        assert error.code == 400 and json.load(error)['error'] == 'invalid_grant'
    else:
        raise RuntimeError('Refresh succeeded after normal OIDC logout')
    print('Normal OIDC logout invalidated the refresh token', flush=True)


def main(platform, image):
    container = f'rems-keycloak-smoke-{uuid4().hex[:10]}'
    volume = f'{container}-data'
    docker('volume', 'create', volume)
    try:
        docker('run', '-d', '--name', container, '--platform', platform, '--pull=never',
               '-p', '127.0.0.1::8080', '-e', 'KC_BOOTSTRAP_ADMIN_USERNAME=admin',
               '-e', 'KC_BOOTSTRAP_ADMIN_PASSWORD=admin', '-e', 'DB_VENDOR=h2',
               '--mount', f'type=volume,source={volume},target=/opt/keycloak/data',
               image, 'start-dev', '--import-realm')
        port = docker('port', container, '8080/tcp').rsplit(':', 1)[1]
        discovery = wait_for_realm(container, f'http://127.0.0.1:{port}/realms/ClientFhirServer')
        print('Compose-style startup, realm import, discovery, and Docker health passed', flush=True)
        check_authentication(discovery)
    except (AssertionError, OSError, RuntimeError, subprocess.SubprocessError):
        subprocess.run(['docker', 'logs', '--tail', '35', container], check=False)
        raise
    finally:
        subprocess.run(['docker', 'rm', '-f', container], stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL, check=False)
        subprocess.run(['docker', 'volume', 'rm', volume], stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL, check=False)


if __name__ == '__main__':
    if len(sys.argv) != 3 or sys.argv[1] not in ('linux/arm64', 'linux/amd64'):
        raise SystemExit('Usage: smoke.py linux/arm64|linux/amd64 IMAGE')
    main(*sys.argv[1:])
