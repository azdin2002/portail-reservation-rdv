// Charge CPU pour la démo HPA. Aucun jeton réel ne doit être écrit dans ce fichier.
// BASE_URL : URL renvoyée par `minikube service -n rdv rdv-nginx --url`.
// DEMO_TOKEN : même valeur que la clé DEMO_TOKEN du Secret rdv-secrets.
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || '';
const DEMO_TOKEN = __ENV.DEMO_TOKEN || '';

export const options = {
  stages: [
    { duration: '1m', target: 50 }, // montée
    { duration: '3m', target: 50 }, // palier
    { duration: '30s', target: 0 }, // descente
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<2000'],
  },
};

export function setup() {
  if (!BASE_URL) {
    throw new Error('BASE_URL is required, e.g. $(minikube service -n rdv rdv-nginx --url)');
  }
  if (!DEMO_TOKEN) {
    throw new Error('DEMO_TOKEN is required (export DEMO_TOKEN=...). Never commit it.');
  }
}

export default function () {
  // DemoController : GET /api/demo/cpu?ms=... avec l'en-tête X-Demo-Token.
  // Le service plafonne la durée à 2000 ms ; 500 ms reste dans la limite.
  const url = `${BASE_URL}/api/demo/cpu?ms=500`;
  const params = { headers: { 'X-Demo-Token': DEMO_TOKEN } };

  const response = http.get(url, params);

  check(response, {
    'demo cpu returns 200': (r) => r.status === 200,
  });

  sleep(1);
}
