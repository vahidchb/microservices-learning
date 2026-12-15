#!/bin/bash
# ساخت کلید خصوصی RSA (۲۰۴۸ بیت) برای UAA و ذخیره آن در Vault
# (KV نسخه ۲، مسیر secret/uaa، با نام uaa-signing-key).
# کلید به‌صورت Base64 از بایت‌های DER (قالب PKCS8) ذخیره می‌شود تا UAA
# در استارتاپ راحت بخواندش (JwtKeyProvider). کلید عمومی را لازم نیست
# نگه داریم: UAA خودش از روی کلید خصوصی درش می‌آورد و در JWKS منتشر می‌کند.
# بعد از بالا آوردن Vault اجرا شود؛ UAA بعد از این دستور استارت می‌شود —
# چون کلید را فقط در استارتاپ از Vault می‌خواند.
# اگر دوباره اجرا شود، کلید تازه می‌شود و توکن‌های قبلی باطل می‌شوند؛
# پس بعد از seed دوباره، UAA را ری‌استارت کن.
# روی کامپیوتر خودت (ویندوز): در Git Bash اجرا کن (openssl و base64 آنجا هست).
set -e
VAULT_ADDR="${VAULT_ADDR:-http://localhost:8200}"
VAULT_TOKEN="${VAULT_TOKEN:-root}"

# کلید را در یک فایل موقت بساز و بعد از استفاده پاکش کن —
# کلید خصوصی نباید روی دیسک بماند، جایش فقط Vault است.
TMPKEY=$(mktemp)
TMPPKCS8=$(mktemp)
trap 'rm -f "$TMPKEY" "$TMPPKCS8"' EXIT
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -outform DER -out "$TMPKEY" 2>/dev/null
# خروجی genpkey قالب سنتی PKCS#1 است؛ جاوا (PKCS8EncodedKeySpec) قالب PKCS8 می‌خواهد،
# پس یک قدم تبدیل لازم است — بدون آن UAA در استارتاپ با algid parse error می‌ایستد
openssl pkcs8 -topk8 -nocrypt -inform DER -in "$TMPKEY" -outform DER -out "$TMPPKCS8" 2>/dev/null
KEY=$(base64 -w0 "$TMPPKCS8")
curl -sf -X PUT -H "X-Vault-Token: $VAULT_TOKEN" \
  -d "{\"data\":{\"uaa-signing-key\":\"$KEY\"}}" \
  "$VAULT_ADDR/v1/secret/data/uaa" > /dev/null
echo "کلید خصوصی RSA در Vault ذخیره شد (secret/uaa)"
