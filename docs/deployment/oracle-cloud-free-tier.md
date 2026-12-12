# Free showcase deployment on Oracle Cloud

This guide deploys OfferBound as a **showcase**, not as a production service. It keeps the existing React frontend, Spring Boot API, FastAPI AI service, MySQL database, resume uploads, and live **Personalized AI Mock Interview** feature.

## Hosting plan

- Oracle Cloud Infrastructure (OCI) Always Free Ampere A1 Linux VM, within the current Always Free allowance (up to 2 OCPUs / 12 GB RAM).
- Ubuntu 22.04 or 24.04 ARM64 image.
- Docker Compose for all application services.
- DuckDNS free subdomain for a hostname; Caddy obtains HTTPS certificates.
- Persistent Docker volumes for MySQL and uploaded resumes.

Always Free capacity is not guaranteed. If the selected home region reports insufficient capacity, retry later or check another eligible availability domain in that home region. Do not create paid resources to work around the capacity error if the budget must remain zero.

Official references:
- [OCI Free Tier](https://www.oracle.com/cloud/free/)
- [OCI Always Free resources](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)
- [DuckDNS](https://www.duckdns.org/)

## 0. Before starting

You need:
- An OCI account. OCI asks for a supported payment card for identity verification and may place a temporary authorization hold. Do not upgrade to Pay As You Go or create resources that are not marked Always Free.
- A GitHub account with access to this repository (it is currently private).
- A Gemini API key. Provider usage may be separately billed or quota-limited; hosting being free does not make Gemini usage free.
- A computer with an SSH client.

Do not use real candidate resumes or personal data in a public demo. Use synthetic sample resumes and a clearly labelled demo account. Never commit secrets or populated environment files.

## 1. Create the free VM

1. Sign in to the [OCI Console](https://cloud.oracle.com/).
2. Open **Compute → Instances → Create instance**.
3. Choose a name such as `offerbound-showcase`.
4. Select an Ubuntu ARM64 image (22.04 or 24.04).
5. Select **VM.Standard.A1.Flex** and allocate no more than **2 OCPUs and 12 GB memory total**. Confirm the instance is labelled Always Free before creating it.
6. Use a boot volume within the Always Free storage allowance. Keep the disk large enough for Docker images, the database, and resume uploads; 50 GB is a reasonable starting point if available within your free storage quota.
7. Add your SSH public key and create the instance.
8. Record its public IPv4 address.

Do not enable paid add-ons. Oracle's free capacity can be unavailable in some regions.

## 2. Allow web traffic

In the VM's Virtual Cloud Network security list or Network Security Group, allow inbound:
- TCP 22 from your own public IP only (SSH).
- TCP 80 from 0.0.0.0/0 (HTTP and certificate validation).
- TCP 443 from 0.0.0.0/0 (HTTPS).

Do not open ports 3306, 8000, or 8081. MySQL, FastAPI, and Spring Boot are internal Compose services and should not be directly exposed.

Also check the Ubuntu firewall after connecting. If UFW is enabled, allow OpenSSH, 80/tcp, and 443/tcp.

## 3. Get a free HTTPS hostname

1. Open [DuckDNS](https://www.duckdns.org/) and sign in.
2. Create a subdomain, for example `offerbound-demo.duckdns.org`.
3. Set its IPv4 address to the VM's public IPv4 address.
4. Wait for DNS to resolve before starting Caddy. If the VM's public IP changes, update the DuckDNS record.
5. Keep your DuckDNS token private. Never put it in this repository.

The DuckDNS subdomain is the hostname for the app; no paid custom domain is needed. Caddy in the Compose stack uses this hostname to request and renew HTTPS certificates. Ports 80 and 443 must be reachable from the internet.

## 4. Connect and install Docker

From a terminal on your computer:

```bash
ssh -i /path/to/your_private_key ubuntu@YOUR_VM_PUBLIC_IP
```

On the VM:

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl git
curl -fsSL https://get.docker.com -o install-docker.sh
sudo sh install-docker.sh
sudo usermod -aG docker "$USER"
newgrp docker
docker --version
docker compose version
```

If Docker's convenience installer is unsuitable for your environment, follow the official Docker Engine installation instructions for Ubuntu. Do not run the application as root unnecessarily.

## 5. Give the VM read-only access to the private repository

Because OfferBound is currently private, the VM needs authenticated Git access.

Recommended: create a **read-only deploy key** in GitHub:
1. On the VM, run `ssh-keygen -t ed25519 -C offerbound-showcase-deploy`.
2. Display the public key with `cat ~/.ssh/id_ed25519.pub`.
3. In GitHub, open the OfferBound repository → **Settings → Deploy keys → Add deploy key**.
4. Add the public key and leave **Allow write access** unchecked.
5. Verify SSH access with `ssh -T git@github.com`.

Do not share or commit the private key. If the repository is made public later, this deploy key can be removed.

## 6. Clone the deployment branch

The deployment scaffold is on `feature/production-readiness` and its pull request is still a draft. Clone that branch explicitly:

```bash
git clone --branch feature/production-readiness git@github.com:jagruthigadila564-dotcom/OfferBound.git
cd OfferBound
```

Do not deploy from an unreviewed branch by silently switching to `main`. Keep the draft PR unmerged until you have reviewed the changes and completed the release checks.

## 7. Configure deployment secrets

```bash
cp .env.production.example .env
chmod 600 .env
```

Generate unique secrets on the VM:

```bash
openssl rand -hex 32
openssl rand -hex 32
openssl rand -base64 48
```

Edit `.env` and set:
- `APP_DOMAIN`: your exact DuckDNS hostname, without `https://` or a trailing slash.
- `DATABASE_PASSWORD`: first generated secret.
- `MYSQL_ROOT_PASSWORD`: second generated secret.
- `JWT_SECRET`: third generated secret.
- `GEMINI_API_KEY`: your Gemini key.

Keep the generated values only in the VM's `.env` file. Never paste them into chat, GitHub issues, screenshots, or commits. Do not reuse a secret from development. Confirm `.env` is ignored by Git before proceeding.

## 8. Build and start OfferBound

First validate the Compose configuration:

```bash
docker compose config --quiet
```

Then build and start the stack:

```bash
docker compose up -d --build
docker compose ps
```

The first build may take several minutes. On an ARM64 VM, Docker should select compatible ARM64 base images. If a build fails with an architecture or unsupported-platform error, stop and investigate; do not add `platform: linux/amd64` as a blind workaround because emulation can be slow and memory-intensive.

Check logs:

```bash
docker compose logs --tail=100 caddy frontend backend ai-service db
```

Caddy should obtain a certificate after DNS has propagated and inbound ports 80/443 are reachable.

## 9. Verify the showcase

Open `https://YOUR_DUCKDNS_HOSTNAME` in a browser.

Test using synthetic data:
1. Register a demo account and sign in.
2. Upload a small, non-sensitive PDF resume.
3. Run resume analysis against a sample job description.
4. Generate and export a tailored resume.
5. Start **Personalized AI Mock Interview** and verify microphone permission, voice questions, typed fallback, follow-up questions, and feedback.
6. Sign out and sign back in.
7. Restart the stack and confirm the database and uploaded resume persist.

Browser microphone access requires HTTPS. The live interview may depend on browser speech-recognition support and the browser's speech service. Explain this to demo users and obtain their consent.

## 10. Backups, updates, and cost controls

A Docker volume is persistent across container recreation, but it is not a backup. Before inviting anyone:
- Make encrypted backups of the MySQL database and resume volume to storage outside the VM.
- Test restoring those backups.
- Monitor VM disk and memory use.
- Set provider-side Gemini quota/budget controls where available and use synthetic short resumes for demonstrations.
- Keep MySQL and the AI service private; only Caddy should publish ports 80/443.
- Do not promise uptime or production-grade privacy for this free single-VM demo.

To update after reviewing a new commit:

```bash
git fetch origin
git checkout feature/production-readiness
git pull --ff-only origin feature/production-readiness
docker compose up -d --build
docker compose ps
```

Before updating, back up the database and uploads. Do not run database migrations against an existing database without first rehearsing them on a restored copy.

## Troubleshooting

- **Out of host capacity:** wait and retry, or try another eligible availability domain in the home region. Do not choose paid compute.
- **Caddy certificate error:** confirm DuckDNS resolves to the VM's public IP and TCP 80/443 are open in both OCI networking and the VM firewall.
- **Frontend loads but API fails:** inspect `docker compose logs backend caddy`; verify the hostname in `APP_DOMAIN` matches the browser hostname exactly.
- **AI requests fail:** check `docker compose logs ai-service` and verify the Gemini key, model availability, quota, and network access.
- **Microphone unavailable:** use the HTTPS hostname, grant microphone permission, and test in a supported browser.
- **Disk/memory pressure:** inspect `df -h`, `free -h`, and `docker stats`; keep demo uploads small and remove unused Docker build cache carefully.

## Showcase publication checklist

Before making the GitHub repository public or putting a public demo link on a resume:
- Rotate any credentials that may have appeared in any Git commit, including deleted files and old commits.
- Inspect Git history for personal resumes, private data, API keys, passwords, and certificates. Removing a file from the latest commit does not remove it from history.
- Decide on history cleanup only after a verified backup and explicit approval; rewriting history affects clones and pull requests.
- Finish the remaining security and release checks in [PRODUCTION_READINESS.md](../../PRODUCTION_READINESS.md).

The repository is currently private and the production-readiness PR is still a draft. This guide does not make the project production-ready or automatically make the repository public.
