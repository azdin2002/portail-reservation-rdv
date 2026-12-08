# k6 — charge pour la démo HPA

`load.js` génère de la charge sur `GET /api/demo/cpu?ms=500` avec l'en-tête `X-Demo-Token`. L'API brûle 500 ms de CPU par requête (plafond 2000 ms dans `DemoService`), ce qui fait monter l'utilisation CPU du Deployment `rdv-backend` et déclenche le HPA.

## Prérequis

- k6 installé (`k6 version`) **ou** Docker : la forme `docker run` ci-dessous évite d'installer k6.
- `minikube addons enable metrics-server` (le HPA lit les métriques CPU via metrics-server).
- `DEMO_ENABLED: "true"` dans `devops/kubernetes/configmap.yaml` (déjà réglé pour la démo).
- Le Secret `rdv-secrets` créé selon `devops/README.md` §3, avec une valeur pour `DEMO_TOKEN`.
- Les pods `Running`/`Ready` et l'URL du NodePort : `minikube service -n rdv rdv-nginx --url`.

## Lancer le test

Toujours définir `BASE_URL` depuis `minikube service` avant le lancement.

Avec k6 installé :

```bash
export BASE_URL="$(minikube service -n rdv rdv-nginx --url)"
export DEMO_TOKEN=CHANGE_ME   # même valeur que le --from-literal=DEMO_TOKEN du Secret
k6 run devops/k6/load.js
```

Sans installer k6 (depuis la racine du dépôt, sur un hôte Linux/WSL avec Docker) :

```bash
export BASE_URL="$(minikube service -n rdv rdv-nginx --url)"
export DEMO_TOKEN=CHANGE_ME
docker run --rm -i --network host -e BASE_URL -e DEMO_TOKEN grafana/k6 run - < devops/k6/load.js
```

`BASE_URL` est **obligatoire** : `setup()` échoue immédiatement si elle manque. Avec le pilote `docker` de Minikube — et depuis WSL — le NodePort n'est généralement pas joignable sur `http://localhost:30080` : utiliser l'URL renvoyée par `minikube service`. `DEMO_TOKEN` est également obligatoire et lu depuis l'environnement : **ne jamais écrire de jeton réel dans un fichier du dépôt**.

Le profil monte à ~50 utilisateurs virtuels en 1 minute, reste à 50 pendant ~3 minutes, puis redescend en 30 secondes. Seuils de départ (à ajuster après mesure) : `http_req_failed` < 1 % et `http_req_duration` p95 < 2000 ms. Chaque réponse doit être `200` ; une 401 signifie un jeton absent ou erroné, une 404 signifie `DEMO_ENABLED=false`.

Ne pas relancer `kubectl apply -k devops/kubernetes` pendant le test de charge : cela réinitialise `replicas: 2` même si le HPA était monté à 4 ; le HPA corrige en ~1 minute, mais le retour à 2 en pleine démo paraît anormal.

## Observer

Dans un autre terminal, pendant le test :

```bash
kubectl -n rdv get hpa -w
kubectl -n rdv get pods -w
kubectl -n rdv top pods
```

À capturer pour la démo :

- la colonne `REPLICAS` du HPA passant de `2` à plus de `2` (max `5`) puis revenant à `2` après le refroidissement (~5 minutes) ;
- le `TARGETS` CPU proche de 50 % ;
- le résumé k6 (`checks`, `http_req_duration p95`, `http_req_failed`) ;
- une capture du graphique HPA ou des sorties `get hpa -w` / `get pods -w`.

## Ce qui est manuel

L'agent ne peut ni installer k6, ni démarrer Minikube, ni lancer `kubectl -w`, ni lire un vrai `DEMO_TOKEN`. Le script n'a donc pas été exécuté : la syntaxe a été vérifiée avec `node --check`, ce qui **ne remplace pas** une exécution k6. Le passage effectif de 2 à plus de 2 réplicas est un contrôle manuel.
