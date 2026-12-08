# Nagios — supervision Kubernetes et API

Nagios Core est installé sur Ubuntu WSL, en dehors du cluster Minikube.

## Architecture

Nagios interroge Kubernetes avec `kubectl` (ServiceAccount en lecture seule, RBAC dans `rbac.yaml`) et interroge l'API à travers l'edge Nginx sur le NodePort. L'API et PostgreSQL ne sont pas exposés directement : tout passe par `rdv-nginx`.

## Fichiers

- `plugins/check_kubernetes` : vérifie les nœuds Ready et les pods du namespace `rdv`.
- `conf/kubernetes.cfg` : 2 commandes kubectl, 1 commande `check_http`, 4 services.

## Installation

Copier le plugin :

```bash
sudo install -o root -g root -m 755 \
  plugins/check_kubernetes \
  /usr/lib/nagios/plugins/check_kubernetes
```

Copier la configuration Nagios :

```bash
sudo install -o root -g root -m 644 \
  conf/kubernetes.cfg \
  /etc/nagios4/conf.d/kubernetes.cfg
```

Le plugin standard `check_http` doit être présent dans `/usr/lib/nagios/plugins` (paquet Nagios plugins de la distribution). Valider puis redémarrer Nagios :

```bash
sudo nagios4 -v /etc/nagios4/nagios.cfg
sudo systemctl restart nagios4
```

### Kubeconfig de l'utilisateur `nagios`

Le plugin s'exécute sous l'utilisateur `nagios` : cet utilisateur doit pouvoir lire `/var/lib/nagios/.kube/config`. Ce kubeconfig contient le jeton du ServiceAccount `nagios-monitor` (namespace `monitoring`) défini dans `rbac.yaml`, lié au ClusterRole `nagios-read-only` : `get`/`list`/`watch` uniquement, aucun accès aux Secrets. Ne jamais committer ce kubeconfig ni ce jeton.

Tester les permissions avec :

```bash
sudo -u nagios kubectl get pods -n rdv
# si KUBECONFIG n'est pas défini pour l'utilisateur nagios :
sudo -u nagios kubectl --kubeconfig=/var/lib/nagios/.kube/config get pods -n rdv
```

Un `Forbidden` signifie que le ServiceAccount n'est pas lié à `nagios-read-only` ; une erreur d'ouverture du fichier signifie que le kubeconfig n'est pas lisible par `nagios`.

## Hôte et port du NodePort (macros)

`kubernetes.cfg` utilise `$USER3$` pour l'hôte et `$USER4$` pour le port dans la commande `check_http_nodeport`. Définir ces macros dans `/etc/nagios4/resource.cfg` (fichier de l'hôte, **jamais commité**) :

```text
$USER3$=127.0.0.1
$USER4$=30080
```

Si ces macros sont déjà utilisées, choisir deux autres macros `$USERn$` libres et les remplacer dans `conf/kubernetes.cfg`.

Comment choisir l'hôte et le port :

- si `minikube ip` est joignable depuis la machine où tourne Nagios, mettre la valeur renvoyée par `minikube ip` dans `$USER3$` et `30080` (le NodePort de `rdv-nginx`) dans `$USER4$` ;
- sinon, lancer `minikube service -n rdv rdv-nginx --url` et utiliser l'hôte et le port de l'URL affichée pour `$USER3$` et `$USER4$`.

Avec le pilote `docker` de Minikube, l'IP Minikube n'est souvent **pas** joignable depuis WSL ou une VM : dans ce cas, utiliser la seconde méthode (`minikube service --url`), même si l'hôte affiché est `127.0.0.1` avec un port tunnelisé. Le `localhost:30080` montré plus haut n'est qu'un point de départ, pas une valeur garantie.

## Les 4 checks

| Service | Commande | Attendu |
|---|---|---|
| Kubernetes Node | `check_kubernetes node` | tous les nœuds `Ready` |
| Kubernetes Pods | `check_kubernetes pods` (namespace `rdv` par défaut) | aucun pod `CrashLoopBackOff`/`Error`, conteneurs `Ready` |
| Frontend healthz | `check_http` sur `/healthz` | `200` (`ok`) |
| API services | `check_http` sur `/api/services` | `200` (JSON) |

`check_http` considère un `200` comme normal par défaut. Le plugin `check_kubernetes` cherche `kubectl` dans le `PATH` (repli : `/usr/local/bin/kubectl`) et limite les pods au namespace `rdv` : `check_kubernetes pods [namespace]` accepte un autre namespace en argument. Les codes de sortie Nagios sont conservés : `0` OK, `2` CRITICAL, `3` UNKNOWN (y compris si `kubectl` échoue).

`/actuator` n'est **pas** joignable depuis l'extérieur : l'edge Nginx renvoie `404` pour `/actuator*` et le backend est en Service `ClusterIP`. On ne le supervise donc pas avec `check_http`.

## Prouver l'alerte

Observer le service **API services** dans Nagios, puis dans un terminal :

```bash
kubectl -n rdv scale deploy/rdv-backend --replicas=0
# attendre le prochain check : API services passe CRITICAL (l'edge répond 502)

kubectl -n rdv scale deploy/rdv-backend --replicas=2
# au check suivant : retour à OK
```

Résultat attendu pendant la panne simulée :

- **API services** passe **CRITICAL** : l'edge Nginx n'a plus d'upstream `rdv-backend` et répond `502`.
- **Kubernetes Pods** reste **OK** : zéro pod signifie aucun pod `CrashLoopBackOff`/`Error` ; ne pas s'attendre à un check rouge ici.
- **Frontend healthz** reste **OK** : `/healthz` est servi par Nginx lui-même, sans dépendre du backend.
- **Kubernetes Node** reste **OK**.

À `0` réplicas, le HPA ne peut pas agir (aucun pod dont mesurer le CPU) : la restauration doit être faite manuellement avec `kubectl -n rdv scale deploy/rdv-backend --replicas=2`.

## Dépannage

| Symptôme | Action |
|---|---|
| `UNKNOWN - kubectl not found` | Installer `kubectl` dans le `PATH` ou conserver `/usr/local/bin/kubectl` |
| `UNKNOWN - Kubernetes API inaccessible` | Vérifier le jeton de `/var/lib/nagios/.kube/config` (durée de vie limitée) et `minikube status` |
| `CRITICAL` sur `healthz` ou `API services` | Vérifier `$USER3$`/`$USER4$`, `minikube service -n rdv rdv-nginx --url` et les pods `rdv-nginx` / `rdv-backend` |

## Sécurité

Le kubeconfig et le jeton du ServiceAccount restent localement dans `/var/lib/nagios/.kube/config`. Ne jamais committer de kubeconfig, jeton, mot de passe ou secret Kubernetes dans ce dépôt. Le jeton du ServiceAccount a une durée de vie limitée et doit être renouvelé.

## Ce qui est manuel

L'agent ne peut ni installer Nagios, ni écrire dans `/etc/nagios4`, ni démarrer Minikube, ni faire un `kubectl scale`. La validation Nagios (`nagios4 -v`), le tableau de bord vert, le passage CRITICAL puis OK et les captures d'écran sont donc des contrôles manuels.
