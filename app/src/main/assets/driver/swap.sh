# Turns the swap file on or off. Root starts it:
#   sh swap.sh on <file> <size in MB> <free space in MB that the creation needs> <size in bytes>
#   sh swap.sh off <file>
# The shell of the console counts with 32 bits, so it cannot compute the bytes.
# The last line is the result: done, no space, or failed. The line before it says why the file was written.
ACTION=$1
FILE=$2
MB=$3
FREE=$4
BYTES=$5

is_active() { grep -q "^$FILE[[:space:]]" "${SWAPS:-/proc/swaps}"; }

if [ "$ACTION" = off ]; then
  # A file that the kernel still uses must stay.
  is_active && swapoff "$FILE"
  if is_active; then echo failed; exit 1; fi
  rm -f "$FILE"
  echo done
  exit 0
fi

is_active && { echo done; exit 0; }
size=$(stat -c %s "$FILE" 2>/dev/null)
why="size ${size:-none}"
if [ "$size" = "$BYTES" ]; then
  if why=$(swapon -p 0 "$FILE" 2>&1); then
    echo done
    exit 0
  fi
fi
rm -f "$FILE"
free=$(df -k "${FILE%/*}" | tail -n 1 | awk '{ print int($4 / 1024) }')
[ "${free:-0}" -ge "$FREE" ] || { echo "no space"; exit 1; }
if dd if=/dev/zero of="$FILE" bs=1048576 count="$MB" 2>/dev/null && chmod 600 "$FILE" && mkswap "$FILE" > /dev/null &&
  swapon -p 0 "$FILE"; then
  echo "created, before: $why"
  echo done
  exit 0
fi
rm -f "$FILE"
echo failed
exit 1
