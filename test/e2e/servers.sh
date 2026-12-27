#!/bin/bash
# Real servers for the emulator: containers with systemd-free sshd and the real DartPanel agent program (signature checked by its hash in the signed manifest).
set -euo pipefail
D="${DOCKER:-docker}"; NET="${NET:-}"
cd "$(dirname "$0")"; mkdir -p work; cd work
curl -fsSL "https://console.dartpanel.com/api/v1/agent/binary?arch=amd64" -o agent
curl -fsSL "https://console.dartpanel.com/api/v1/agent/manifest?arch=amd64" -o manifest.json; cat manifest.json; echo
grep -q "$(sha256sum agent | cut -d' ' -f1)" manifest.json
chmod 755 agent
rm -f k_*; ssh-keygen -q -t ed25519 -N '' -f k_ed; ssh-keygen -q -t rsa -b 3072 -N 'phrase1' -f k_rsa; ssh-keygen -q -t ecdsa -N '' -m PEM -f k_ec
cat k_ed.pub k_rsa.pub k_ec.pub > keys.pub
cat > start.sh <<'S'
#!/bin/sh
ssh-keygen -A >/dev/null; mkdir -p /run/sshd
[ "$HOSTKEYS" = rsa ] && rm -f /etc/ssh/ssh_host_e*
rm -f /run/nologin; sed -i '/pam_loginuid/d' /etc/pam.d/* # a container cannot set it
exec /usr/sbin/sshd -D -e $SSHD -o PasswordAuthentication=yes -o PermitRootLogin=yes -o MaxStartups=50
S
chmod +x start.sh
common='echo root:rootpass | chpasswd; useradd -m -s /bin/bash admin; echo admin:adminpass | chpasswd; useradd -m -s /bin/bash free; echo free:freepass | chpasswd; useradd -m -s /bin/bash nobodyx; echo nobodyx:nopass | chpasswd; echo "admin ALL=(ALL) ALL" > /etc/sudoers.d/a; echo "free ALL=(ALL) NOPASSWD: ALL" > /etc/sudoers.d/b; chmod 440 /etc/sudoers.d/*; for h in /root /home/admin /home/free; do mkdir -p $h/.ssh; cp /keys.pub $h/.ssh/authorized_keys; chmod 700 $h/.ssh; chmod 600 $h/.ssh/authorized_keys; done; chown -R admin: /home/admin/.ssh; chown -R free: /home/free/.ssh'
ag='mkdir -p /opt/dartpanel/agent /usr/local/bin; mv /agent /opt/dartpanel/agent/dartpanel-agent; ln -s /opt/dartpanel/agent/dartpanel-agent /usr/local/bin/dartpanel; ln -s /opt/dartpanel/agent/dartpanel-agent /usr/sbin/dartpanel'
mk(){ printf 'FROM docker.io/library/%s\nRUN %s\nCOPY keys.pub start.sh /\nCOPY agent /agent\nRUN %s; %s\nCMD ["/start.sh"]\n' "$2" "$3" "$common" "$4" > "Dockerfile.$1"; $D build $NET -q -t "dpr-$1" -f "Dockerfile.$1" . ; }
deb='apt-get update -qq && apt-get install -y -qq openssh-server sudo iproute2 >/dev/null'
mk deb13 debian:13 "$deb" "$ag" & mk ubu22 ubuntu:22.04 "$deb" "$ag" & mk alma9 almalinux:9 'dnf install -y -q openssh-server sudo iproute shadow-utils passwd >/dev/null' "$ag" & mk noagent debian:12 "$deb" 'rm /agent' & wait
P=""; [ "$D" = docker ] || P=localhost/
run(){ $D rm -f "$1" >/dev/null 2>&1 || true; $D run -d --cap-add AUDIT_WRITE --name "$1" --hostname "$1" -p "$2:22" "${@:4}" "$P$3" >/dev/null; }
run s1 2201 dpr-deb13; run s2 2202 dpr-ubu22; run s3 2203 dpr-alma9; run s4 2204 dpr-deb13 -e HOSTKEYS=rsa; run s5 2205 dpr-noagent; run s6 2206 dpr-deb13 -e "SSHD=-o PermitRootLogin=no"; run s7 2207 dpr-ubu22
sleep 3; for n in 1 2 3 4 5 6 7; do ssh-keyscan -p 220$n 127.0.0.1 2>/dev/null | wc -l; done
$D exec s1 dartpanel status; $D exec -u admin s3 sh -c 'echo adminpass | sudo -S -p "" dartpanel status' | grep -c "Access: FULL"
