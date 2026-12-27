#!/usr/bin/env python3
import json
import os
import plistlib
import ssl
import subprocess
import sys
import time
import urllib.request

HOME = os.path.expanduser("~/.config/power-monitoring")
SPOOL = os.path.join(HOME, "spool.txt")
MAX_AGE_PROMETHEUS_ACCEPTS = 7 * 24 * 3600


def read_config(path):
    with open(path) as f:
        pairs = (line.strip().split("=", 1) for line in f if "=" in line)
        return {k: v for k, v in pairs}


MILLIWATTS_PER_WATT = 1e3
MICROWATT_HOURS_PER_WATT_HOUR = 1e6


def read_telemetry():
    out = subprocess.run(
        ["/usr/sbin/ioreg", "-r", "-a", "-c", "AppleSmartBattery"],
        capture_output=True, check=True, timeout=20,
    ).stdout
    return plistlib.loads(out)[0]["PowerTelemetryData"]


def to_samples(telemetry, now):
    return [
        {"name": "mac_system_power_watts", "value": telemetry["SystemPowerIn"] / MILLIWATTS_PER_WATT, "time": now},
        {
            "name": "mac_wall_energy_wh_total",
            "value": telemetry["AccumulatedWallEnergyEstimate"] / MICROWATT_HOURS_PER_WATT_HOUR,
            "time": now,
        },
    ]


def to_otlp(samples, device):
    points = {}
    for sample in samples:
        points.setdefault(sample["name"], []).append({
            "timeUnixNano": str(sample["time"] * 10**9),
            "asDouble": sample["value"],
            "attributes": [{"key": "device", "value": {"stringValue": device}}],
        })
    metrics = [{"name": name, "gauge": {"dataPoints": p}} for name, p in points.items()]
    service = {"key": "service.name", "value": {"stringValue": "mac"}}
    return {"resourceMetrics": [{
        "resource": {"attributes": [service]},
        "scopeMetrics": [{"metrics": metrics}],
    }]}


def read_spool(now):
    samples = []
    if os.path.exists(SPOOL):
        with open(SPOOL) as f:
            for line in f:
                try:
                    sample = json.loads(line)
                    if now - sample["time"] < MAX_AGE_PROMETHEUS_ACCEPTS:
                        samples.append(sample)
                except (ValueError, TypeError, KeyError):
                    print("skipped a broken spool line", file=sys.stderr)
    return samples


def push(config, samples):
    tls = ssl.create_default_context(cafile=os.path.join(HOME, "ca.crt"))
    tls.load_cert_chain(os.path.join(HOME, "client.crt"), os.path.join(HOME, "client.key"))
    request = urllib.request.Request(
        config["URL"].rstrip("/") + "/api/v1/otlp/v1/metrics",
        data=json.dumps(to_otlp(samples, config["DEVICE"])).encode(),
        headers={"Content-Type": "application/json"},
    )
    urllib.request.urlopen(request, timeout=10, context=tls).close()


def main():
    config = read_config(os.path.join(HOME, "agent.env"))
    now = int(time.time())
    samples = read_spool(now) + to_samples(read_telemetry(), now)
    try:
        push(config, samples)
    except OSError as error:
        with open(SPOOL + ".tmp", "w") as f:
            f.writelines(json.dumps(sample) + "\n" for sample in samples)
        os.replace(SPOOL + ".tmp", SPOOL)
        print(f"push failed, {len(samples)} samples kept: {error}", file=sys.stderr)
        return 1
    if os.path.exists(SPOOL):
        os.remove(SPOOL)
    return 0


if __name__ == "__main__":
    sys.exit(main())
