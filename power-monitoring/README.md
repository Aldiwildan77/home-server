# Power monitoring

Shows how much electricity the TV and the Mac mini use, in watts, kWh and yen.

    TV app (Kotlin, every 15 min)  --+
                                     +-- push, mTLS --> Prometheus --> HTML page
    Mac agent (launchd, every 60 s) --+

| Folder | What it is |
|---|---|
| `tv-app/` | Android TV app. Sends when the screen was on, from Android's own history. |
| `mac-agent/` | Python script run by launchd. Sends measured power and energy. |
| `prometheus/`, `dashboard/`, `docker-compose.yaml` | Storage, and one HTML page served by nginx. |
| `ansible/` | Installs everything and makes the certificates. |

The TV has no power sensor. Its watts are an estimate: time on x the watts you set under "Tarif dan watt" on the page. The page keeps these settings in the browser.

## Install

Needs macOS with Docker, Ansible, the Android SDK, JDK 21, and ADB debugging turned on in the TV.

1. Give the Mac a fixed address in the router. The address is written into the certificate.
2. Create `ansible/group_vars/mac.yml` (ignored by git):

   ```yaml
   server_ip: 192.168.1.10
   tv_adb: 192.168.1.50:5555
   ingest_bind: 0.0.0.0
   ```

   `server_ip` is this Mac, `tv_adb` is the TV, and `ingest_bind: 0.0.0.0` lets the TV reach Prometheus.

3. Run it:

   ```bash
   cd ansible && ansible-playbook playbook.yml
   ```

Use `--tags metrics`, `--tags mac` or `--tags tv` to install one part.

The page is at <http://localhost:3001>. To open it on your tailnet too, add `dashboard_tailscale_path: /listrik` to `mac.yml`; the page is then at `https://<name of this Mac>.<tailnet name>.ts.net/listrik` and `http://<name of this Mac>/listrik`. HTTPS must be turned on in the Tailscale admin console.

## Add a device

The page finds devices by the `device` label in Prometheus. A new device shows up by itself once it has sent data.

- **Another Android TV:** `ansible-playbook playbook.yml --tags tv -e tv_device=bedroom-tv -e tv_adb=192.168.1.51:5555`
- **Anything else:** push to Prometheus with its own client certificate and a `device` label, using one of these metrics:

  | Metric name ends with | Value | Shown as |
  |---|---|---|
  | `_on` | 1 or 0, one sample every minute | On/off times, cost estimated from the watts set on the page |
  | `_energy_wh_total` | Energy counter in Wh | Measured use per hour |

Samples pushed with `job="history"` (OTLP `service.name`) count as estimates: the page adds them to the totals and marks them "estimasi".

The page makes the name from the label: `bedroom-tv` becomes "Bedroom tv". To choose another name, add it to `NAMES` in `dashboard/index.html`.

## Certificates

`ansible/.secrets/` holds the CA and all keys. Never commit it. To replace every certificate, delete `ansible/.secrets/pki` and run the playbook again.
