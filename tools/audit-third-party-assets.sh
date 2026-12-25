#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUTPUT="${1:-$ROOT/build/reports/third-party-asset-inventory.tsv}"
mkdir -p "$(dirname "$OUTPUT")"

printf 'path\tsha256\tfile_size_bytes\ttype\tembedded_license_metadata\taudit_status\n' > "$OUTPUT"

scan_roots=(
  "$ROOT/app/src/main/assets/Components"
  "$ROOT/app/src/main/assets/Runtime"
  "$ROOT/app/src/main/assets/licenses"
  "$ROOT/app/src/main/assets/RendererLicenses"
  "$ROOT/app/src/main/jniLibs"
  "$ROOT/app/build/generated/zalithRendererJniLibs"
  "$ROOT/app/libs"
)

for root in "${scan_roots[@]}"; do
  [[ -d "$root" ]] || continue
  while IFS= read -r -d '' file; do
    relative="${file#"$ROOT/"}"
    extension="${file##*.}"
    metadata=""
    status="MANUAL_REVIEW_REQUIRED"
    digest=""
    file_size="$(wc -c < "$file" | tr -d ' ')"

    # A Git LFS pointer is a small text file, not the native/archive payload.
    # Record the LFS object's SHA-256 and declared payload size rather than
    # hashing the pointer text and misreporting it as the binary's digest.
    first_line=""
    IFS= read -r first_line < "$file" || true
    if [[ "$first_line" == "version https://git-lfs.github.com/spec/v1" ]]; then
      digest="$(awk '$1 == "oid" && $2 ~ /^sha256:/ { sub(/^sha256:/, "", $2); print $2; exit }' "$file")"
      lfs_size="$(awk '$1 == "size" && $2 ~ /^[0-9]+$/ { print $2; exit }' "$file")"
      if [[ "$digest" =~ ^[0-9a-f]{64}$ && "$lfs_size" =~ ^[0-9]+$ ]]; then
        file_size="$lfs_size"
        status="GIT_LFS_PAYLOAD_NOT_MATERIALIZED"
      else
        digest=""
        status="INVALID_GIT_LFS_POINTER"
      fi
    else
      digest="$(sha256sum "$file" | awk '{print $1}')"
    fi

    if [[ "$status" != GIT_LFS_PAYLOAD_NOT_MATERIALIZED && "$status" != INVALID_GIT_LFS_POINTER ]]; then
      case "$file" in
        *.jar|*.aar|*.zip)
          metadata="$(unzip -Z1 "$file" 2>/dev/null | grep -Ei '(^|/)(LICENSE|LICENCE|NOTICE|COPYING)([-_.][^/]*)?$' | sort -u | paste -sd ';' - || true)"
          if [[ -n "$metadata" ]]; then
            status="NOTICE_CANDIDATE_VERIFY_SCOPE"
          fi
          ;;
        *.tar.xz|*.tar.gz|*.tgz)
          metadata="$(tar -tf "$file" 2>/dev/null | grep -Ei '(^|/)(LICENSE|LICENCE|NOTICE|COPYING)([-_.][^/]*)?$' | sort -u | paste -sd ';' - || true)"
          if [[ -n "$metadata" ]]; then
            status="NOTICE_CANDIDATE_VERIFY_SCOPE"
          fi
          ;;
        *.so)
          status="BINARY_SOURCE_AND_LICENSE_MAPPING_REQUIRED"
          ;;
        *.txt|*.md|LICENSE|NOTICE|COPYING)
          status="NOTICE_DOCUMENT_REVIEW_REQUIRED"
          ;;
      esac
    fi

    printf '%s\t%s\t%s\t%s\t%s\t%s\n' \
      "$relative" "$digest" "$file_size" "$extension" "$metadata" "$status" >> "$OUTPUT"
  done < <(find "$root" -type f -print0 | sort -z)
done

echo "Wrote third-party asset inventory: $OUTPUT"
echo "Git LFS pointer rows report the payload OID and declared size; materialize LFS objects to inspect embedded notices."
echo "This report identifies files and possible embedded notices; it does not determine legal coverage or redistribution permission."
