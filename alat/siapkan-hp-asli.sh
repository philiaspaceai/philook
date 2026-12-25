#!/bin/bash
# Dijalankan SEKALI oleh pemilik di Google Cloud Shell. Mengizinkan GitHub Actions repo ini (cabang main saja) menguji di HP asli
# Firebase Test Lab, tanpa kunci atau kata sandi. Aman diulang. Pakai proyek khusus yang kosong dan tanpa penagihan.
set -euo pipefail; export CLOUDSDK_CORE_DISABLE_PROMPTS=1
REPO_ID=1509558492
P=${1:-$(gcloud projects list --filter='projectId:philook*' --format='value(projectId)')}
if [ -z "$P" ]; then echo "BELUM: tidak ada proyek yang ID-nya diawali philook. Buat dulu di console.firebase.google.com"; exit 1; fi
if [ "$(wc -w <<< "$P")" != 1 ]; then echo "BELUM: ada beberapa proyek philook:"; echo "$P"; exit 1; fi
N=$(gcloud projects describe "$P" --format='value(projectNumber)'); A="uji-hp@$P.iam.gserviceaccount.com"; L=(--project="$P" --location=global)
ulang() { local i; for i in 1 2 3 4 5 6; do "$@" > /dev/null && return 0; echo "   Google belum siap, dicoba lagi..."; sleep "${JEDA:-10}"; done; echo "GAGAL di: $1 $2 $3"; return 1; }

echo "1/4 Menyalakan layanan uji di $P"
ulang gcloud services enable testing.googleapis.com toolresults.googleapis.com iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com cloudresourcemanager.googleapis.com --project="$P"
echo "2/4 Membuat akun penguji"
gcloud iam service-accounts describe "$A" --project="$P" > /dev/null 2>&1 || ulang gcloud iam service-accounts create uji-hp --project="$P" --display-name="Uji HP asli"
ulang gcloud projects add-iam-policy-binding "$P" --member="serviceAccount:$A" --role=roles/editor --condition=None
echo "3/4 Mengenalkan GitHub"
gcloud iam workload-identity-pools describe github "${L[@]}" > /dev/null 2>&1 || ulang gcloud iam workload-identity-pools create github "${L[@]}" --display-name="GitHub Actions"
gcloud iam workload-identity-pools providers describe philook "${L[@]}" --workload-identity-pool=github > /dev/null 2>&1 || ulang gcloud iam workload-identity-pools providers create-oidc philook "${L[@]}" --workload-identity-pool=github --display-name="Repo philook" \
  --issuer-uri="https://token.actions.githubusercontent.com" --attribute-mapping="google.subject=assertion.sub,attribute.repository_id=assertion.repository_id" \
  --attribute-condition="assertion.repository_id == '$REPO_ID' && assertion.ref == 'refs/heads/main'"
echo "4/4 Memberi izin ke repo philook saja"
ulang gcloud iam service-accounts add-iam-policy-binding "$A" --project="$P" --role=roles/iam.workloadIdentityUser --member="principalSet://iam.googleapis.com/projects/$N/locations/global/workloadIdentityPools/github/attribute.repository_id/$REPO_ID"
echo; echo "SELESAI. Kirim baris ini ke Claude (bukan rahasia):"; echo "PHILOOK $P $N"
