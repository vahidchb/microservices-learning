#!/bin/bash
# ساخت یک کلید تصادفی ۲۵۶ بیتی و ذخیره آن در Vault (KV نسخه ۲، مسیر secret/jwt).
# بعد از بالا آوردن Vault اجرا شود؛ سرویس‌ها (auth-service و gateway) بعد از
# این دستور استارت می‌شوند — چون کلید را فقط در استارتاپ از Vault می‌خوانند.
# اگر دوباره اجرا شود، کلید تازه می‌شود و توکن‌های قبلی باطل می‌شوند؛
# پس بعد از seed دوباره، سرویس‌ها را ری‌استارت کن.
# روی کامپیوتر خودت (ویندوز): در Git Bash اجرا کن (openssl آنجا هست).
set -e
VAULT_ADDR="${VAULT_ADDR:-http://localhost:8200}"
VAULT_TOKEN="${VAULT_TOKEN:-root}"

KEY=$(openssl rand -base64 32)
curl -s -X PUT -H "X-Vault-Token: $VAULT_TOKEN" \
  -d "{\"data\":{\"signing-key\":\"$KEY\"}}" \
  "$VAULT_ADDR/v1/secret/data/jwt" > /dev/null
echo "کلید JWT در Vault ذخیره شد (secret/jwt)"
