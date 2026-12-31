# Release installers use marketing versions. EAP installers use build numbers.
def build_number: .build | split(".") | map(tonumber);
def latest($channel): map(select(.type == $channel)) | max_by(build_number);

.WS | map(select(.downloads.linux.link and (.build | test("^[0-9]+(\\.[0-9]+)+$"))))
| latest("release") as $stable
| latest("eap") as $eap
| if ($stable.version // "" | test("^[0-9]+(\\.[0-9]+)+$") | not) then
    error("Missing stable WebStorm version")
  elif $eap and (($eap | build_number) > ($stable | build_number)) then
    [$stable.version, $eap.build] | join(",")
  else
    $stable.version
  end
