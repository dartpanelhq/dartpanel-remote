package com.dartpanel.remote

import java.util.Base64

/** What the app places on a server: one small program that only knows DartPanel's access, and a key that can only start it. */
object Gate {
    const val PATH = "/usr/local/sbin/dartpanel-remote"
    const val MARK = "dartpanel-remote"

    /** The words the gate accepts. Anything else is refused on the server, whoever holds the key. */
    val WORDS = setOf("state", "full", "monitor", "off", "open 30m", "open 2h", "open 1d", "open 7d", "logs on", "logs off")

    // POSIX sh. Runs as the signed-in user, then once more as root through one sudo rule for this file alone.
    val SCRIPT = """
#!/bin/sh
# DartPanel Remote: the only thing a phone's key can start on this server. It reads and changes what DartPanel may do
# here, through the program "dartpanel", and nothing else. Source: DartPanel Remote app, Gate.kt.
PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; export PATH
umask 077
req="${'$'}{1:-${'$'}{SSH_ORIGINAL_COMMAND:-state}}"
case "${'$'}req" in
  "forget "*)
    blob="${'$'}{req#forget }"; f="${'$'}HOME/.ssh/authorized_keys"
    case "${'$'}blob" in ""|*[!A-Za-z0-9+/=]*) echo "@@refused"; exit 64;; esac
    [ -f "${'$'}f" ] || exit 0
    t="${'$'}(mktemp "${'$'}f.XXXXXX")" || exit 1
    grep -vF " ${'$'}blob $MARK" "${'$'}f" > "${'$'}t"; [ ${'$'}? -le 1 ] || { rm -f "${'$'}t"; exit 1; }
    cat "${'$'}t" > "${'$'}f" || exit 1
    rm -f "${'$'}t"; echo "@@forgotten"
    if [ "${'$'}(id -u)" != 0 ] && ! grep -q " $MARK${'$'}" "${'$'}f"; then sudo -n $PATH leave >/dev/null 2>&1; fi
    exit 0;;
  state|full|monitor|off|"open 30m"|"open 2h"|"open 1d"|"open 7d"|"logs on"|"logs off"|leave) ;;
  *) echo "@@refused"; exit 64;;
esac
if [ "${'$'}(id -u)" != 0 ]; then exec sudo -n $PATH "${'$'}req"; fi
LC_ALL=C; TZ=UTC; export LC_ALL TZ
if [ "${'$'}req" = leave ]; then
  case "${'$'}{SUDO_USER:-}" in ""|*[!A-Za-z0-9_-]*) ;; *) rm -f "/etc/sudoers.d/$MARK-${'$'}SUDO_USER";; esac
  exit 0
fi
command -v dartpanel >/dev/null 2>&1 || { echo "@@noagent"; exit 69; }
if [ "${'$'}req" != state ]; then echo "@@did"; dartpanel ${'$'}req </dev/null 2>&1; fi
echo "@@status"; dartpanel status </dev/null 2>&1
echo "@@changes"; dartpanel activity </dev/null 2>&1
echo "@@all"; dartpanel activity --all </dev/null 2>&1
echo "@@ports"; dartpanel ports </dev/null 2>&1
echo "@@end"
""".trimStart()

    val USER = Regex("^[A-Za-z_][A-Za-z0-9_-]{0,31}$")
    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())

    /** Root's part: the gate, and for another user one sudo rule. Nothing secret is in it. */
    fun rootPart(user: String): String {
        require(USER.matches(user))
        return """
PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; export PATH; umask 077
command -v dartpanel >/dev/null 2>&1 || { echo "@@noagent"; exit 0; }
dartpanel status </dev/null 2>&1 | grep -q "^Access: " || { echo "@@noagent"; exit 0; }
mkdir -p /usr/local/sbin && t="${'$'}(mktemp $PATH.XXXXXX)" && echo ${b64(SCRIPT)} | base64 -d > "${'$'}t" && chown 0:0 "${'$'}t" && chmod 0755 "${'$'}t" && mv -f "${'$'}t" $PATH || { echo "@@failed gate"; exit 0; }
""".trim() + (if (user == "root") "" else """

mkdir -p /etc/sudoers.d && t="${'$'}(mktemp /etc/sudoers.d/.$MARK.XXXXXX)" && echo '$user ALL=(root) NOPASSWD: $PATH' > "${'$'}t" && chmod 0440 "${'$'}t" || { echo "@@failed sudo rule"; exit 0; }
if visudo -cf "${'$'}t" >/dev/null 2>&1; then mv -f "${'$'}t" /etc/sudoers.d/$MARK-$user; else rm -f "${'$'}t"; echo "@@failed sudo rule"; exit 0; fi
""".trimEnd()) + "\ncommand -v restorecon >/dev/null 2>&1 && restorecon $PATH /etc/sudoers.d/* >/dev/null 2>&1\necho \"@@ready\"\n"
    }

    /** The user's own part, run as that user: the key line. */
    fun keyPart(type: String, blob: String): String {
        require(type.matches(Regex("^[a-z0-9-]+$")) && blob.matches(Regex("^[A-Za-z0-9+/=]+$")))
        return """
umask 077; d="${'$'}HOME/.ssh"; f="${'$'}d/authorized_keys"
mkdir -p "${'$'}d" && touch "${'$'}f" || { echo "@@failed key"; exit 0; }
if [ -s "${'$'}f" ] && [ -n "${'$'}(tail -c1 "${'$'}f")" ]; then echo >> "${'$'}f"; fi
echo 'restrict,command="$PATH" $type $blob $MARK' >> "${'$'}f" || { echo "@@failed key"; exit 0; }
command -v restorecon >/dev/null 2>&1 && restorecon -R "${'$'}d" >/dev/null 2>&1
echo "@@placed"
""".trim()
    }

    /** One command line that runs a script without a file and without quoting trouble. */
    fun line(script: String, sudo: String = "") = "${sudo}sh -c \"\$(echo ${b64(script)} | base64 -d)\""
}
