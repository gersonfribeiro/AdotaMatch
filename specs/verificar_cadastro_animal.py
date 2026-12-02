"""Valida o cadastro autenticado de um animal em uma instância de teste."""
import json
import sys
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4

base = sys.argv[1].rstrip("/")


def request(path, status=200, *, method="GET", body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urlopen(Request(base + path, data=data, headers=headers, method=method), timeout=10) as response:
            assert response.status == status, (path, response.status, status)
            if response.headers.get_content_type() == "application/json":
                return json.load(response)
            return response.read()
    except HTTPError as error:
        assert error.code == status, (path, error.code, status, error.read().decode())


def account(role):
    credentials = {"email": f"{uuid4()}@example.test", "password": uuid4().hex}
    profile = request("/api/v1/auth/register", 201, method="POST", body={
        **credentials, "role": role, "name": "Perfil de verificação", "phone": "00000000000", "city": "Ubá - MG"
    })
    session = request("/api/v1/auth/login", method="POST", body=credentials)
    assert session["role"] == role and session["id"] == profile["id"]
    assert request("/api/v1/auth/me", token=session["token"])["id"] == profile["id"]
    return session


assert b'id="app"' in request("/login")
assert b'id="app"' in request("/shelter")
guardian = account("GUARDIAN")
adopter = account("ADOPTER")
pet_input = {
    "name": "Animal de verificação", "species": "DOG", "size": "SMALL",
    "energyLevel": 3, "solitaryToleranceHours": 6, "photoUrl": "https://example.test/pet.jpg",
    "biography": "Registro fictício para teste do cadastro.",
    "behavioralNotes": "Gosta de brincadeiras leves.",
    "shelterName": "Perfil de verificação", "shelterCity": "Ubá - MG", "contactWhatsapp": "00000000000"
}
request("/api/v1/pets", 401, method="POST", body=pet_input)
request("/api/v1/pets", 403, method="POST", body=pet_input, token=adopter["token"])
pet = request("/api/v1/pets", 201, method="POST", body=pet_input, token=guardian["token"])
assert pet["registeredByUserId"] == guardian["id"]
assert pet["behavioralNotes"] == pet_input["behavioralNotes"]
assert any(item["id"] == pet["id"] for item in request("/api/v1/pets"))
request(f'/api/v1/pets/{pet["id"]}', 204, method="DELETE", token=guardian["token"])
request("/api/v1/auth/logout", 204, method="POST", token=guardian["token"])
request("/api/v1/auth/me", 401, token=guardian["token"])
print("Login, perfis e cadastro de animal validados.")
