# Activates the swap file, and creates it only when it is missing, has another size or is refused.
# Root starts it: sh swap.sh <file> <size in MB> <free space in MB that the creation needs> <size in bytes>.
# The shell of the console counts with 32 bits, so it cannot compute the bytes.
FILE=$1
MB=$2
FREE=$3
BYTES=$4

grep -q "^$FILE[[:space:]]" "${SWAPS:-/proc/swaps}" && { echo active; exit 0; }
size=$(stat -c %s "$FILE" 2>/dev/null)
why="size ${size:-none}"
if [ "$size" = "$BYTES" ]; then
  if why=$(swapon -p 0 "$FILE" 2>&1); then
    echo used
    exit 0
  fi
fi
rm -f "$FILE"
free=$(df -k "${FILE%/*}" | tail -n 1 | awk '{ print int($4 / 1024) }')
[ "${free:-0}" -ge "$FREE" ] || { echo "no space: $free MB"; exit 1; }
if dd if=/dev/zero of="$FILE" bs=1048576 count="$MB" 2>/dev/null && chmod 600 "$FILE" && mkswap "$FILE" > /dev/null &&
  swapon -p 0 "$FILE"; then
  echo "created, before: $why"
  exit 0
fi
rm -f "$FILE"
echo failed
exit 1
