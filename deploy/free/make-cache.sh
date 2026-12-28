#!/bin/sh
# Runs the app once against a throwaway database and stores the classes it loads.
set -eu
service postgresql start
su postgres -c "psql -qc \"create user app password 'app' createrole\" -c 'create database app owner app'"
cd /app
export DATABASE_URL="postgresql://app:app@localhost:$(pg_lsclusters -h | awk '{print $3}')/app"
export PREPPILOT_PUBLIC_URL=http://localhost PORT=18080
# A stand-in for the AI service. One call through it stores the classes of the AI library too, which take long to load.
export PREPPILOT_AI_KEY=stand-in PREPPILOT_AI_URL=http://localhost:18081
cat >/tmp/ai.json <<'END'
{"id":"1","object":"chat.completion","created":1,"model":"m","choices":[{"index":0,"finish_reason":"stop","message":{"role":"assistant","content":"{\"interviewDate\":null,\"inAmount\":null,\"inUnit\":null,\"minutes\":{\"MONDAY\":60},\"weakTopics\":[]}"}}],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
END
perl -MIO::Socket::INET -e '
  my $server = IO::Socket::INET->new(LocalPort => 18081, Listen => 5, ReuseAddr => 1) or die;
  while (my $call = $server->accept) {
    my $length = 0;
    while (my $line = <$call>) { $length = $1 if $line =~ /^content-length: (\d+)/i; last if $line =~ /^\r?$/ }
    read $call, my $asked, $length;
    open my $file, "<", "/tmp/ai.json"; local $/; my $answer = <$file>;
    print $call "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: ", length $answer, "\r\n\r\n", $answer;
    close $call;
  }' &
ai=$!
CLASS_CACHE="-XX:AOTMode=record -XX:AOTConfiguration=classes.conf" sh start.sh >/tmp/log 2>&1 &
app=$!
for second in $(seq 180); do
  curl -sf localhost:18080/actuator/health/liveness >/dev/null && break
  kill -0 "$app" 2>/dev/null || break
  sleep 1
done
curl -sf localhost:18080/ >/dev/null || { grep -v Skipping /tmp/log | tail -n 50; exit 1; }
api=localhost:18080/api/v1
post() {
  curl -sf -c /tmp/cookies -b /tmp/cookies "$api/auth/csrf"
  curl -s "$3" -c /tmp/cookies -b /tmp/cookies -H "X-XSRF-TOKEN: $(awk '/XSRF/ {print $7}' /tmp/cookies)" \
    -H 'Content-Type: application/json' -d "$2" "$api$1"
}
touch /tmp/cookies
post /auth/login '{"email":"nobody@example.com","password":"not-a-real-one"}' --no-fail
post /auth/register '{"displayName":"Nobody","email":"nobody@example.com","password":"not-a-real-one"}' --fail
post /ai/goal '{"text":"One hour on Mondays","today":"2030-01-01"}' --fail | grep -q '"MONDAY":60'
kill "$ai"
kill "$app"
wait "$app" || true
CLASS_CACHE="-XX:AOTMode=create -XX:AOTConfiguration=classes.conf -XX:AOTCache=classes.aot" sh start.sh >>/tmp/log 2>&1
test -s classes.aot || { grep -v Skipping /tmp/log | tail -n 50; exit 1; }
