#!/bin/sh
# Manage a fixed allowlist of optional, independently packaged PHP extensions.
set -eu

action=${1:-}
version=${2:-}
module=${3:-}
sapi=${4:-}
fail() { echo "!! $*" >&2; exit 1; }
printf '%s\n' "$version" | grep -Eq '^[0-9]+\.[0-9]+$' || fail 'Invalid PHP version.'
cli="/usr/bin/php$version"
fpm="/usr/sbin/php-fpm$version"
ini="/etc/php/$version/mods-available"
[ -x "$cli" ] && [ -x "$fpm" ] || fail "PHP $version CLI or FPM binary is missing."

# Ignore bracketed headings and blank lines, but keep PHP's actual module names.
php_modules() {
    output=$("$1" -m) || return 1
    printf '%s\n' "$output" | awk '/^\[PHP Modules\]$/ { active = 1; next } /^\[Zend Modules\]$/ { exit } active && /^[[:alnum:]_-]+([[:space:]][[:alnum:]_-]+)*$/ { print }'
}

if [ "$action" = inspect ]; then
    cli_modules=$(php_modules "$cli") || fail 'Could not read CLI modules.'
    fpm_modules=$(php_modules "$fpm") || fail 'Could not read FPM modules.'
    [ -n "$cli_modules" ] && [ -n "$fpm_modules" ] || fail 'PHP did not return a module list.'
    printf '%s\n' "$cli_modules" | sed 's/^/CLI:/'
    printf '%s\n' "$fpm_modules" | sed 's/^/FPM:/'
    for config in "$ini"/*.ini; do
        [ -f "$config" ] || continue
        name=${config##*/}
        printf 'INI:%s\n' "${name%.ini}"
    done
    exit 0
fi

case "$module" in
    bcmath|curl|gd|gmp|imagick|intl|ldap|mbstring|redis|soap|xsl|zip) ;;
    *) fail 'This extension cannot be changed from the app.' ;;
esac

case "$action" in
    install)
        export DEBIAN_FRONTEND=noninteractive
        apt-get -o Acquire::Retries=1 -o Acquire::http::Timeout=30 -o Acquire::https::Timeout=30 update
        apt-get --no-remove --no-install-recommends -y install "php$version-$module"
        [ -f "$ini/$module.ini" ] || fail "APT finished but did not register $module for PHP $version."
        ;;
    enable|disable)
        case "$sapi" in
            cli) binary=$cli ;;
            fpm) binary=$fpm ;;
            *) fail 'Choose CLI or FPM.' ;;
        esac
        [ -f "$ini/$module.ini" ] || fail "Install $module for PHP $version first."
        if [ "$action" = enable ]; then
            phpenmod -v "$version" -s "$sapi" "$module"
        else
            phpdismod -v "$version" -s "$sapi" "$module"
        fi
        configured=$(php_modules "$binary") || fail 'PHP could not read the updated configuration.'
        [ -n "$configured" ] || fail 'PHP did not return a module list.'
        loaded=no
        if printf '%s\n' "$configured" | grep -Fixq -- "$module"; then loaded=yes; fi
        if [ "$action:$loaded" != enable:yes ] && [ "$action:$loaded" != disable:no ]; then
            fail "PHP did not apply the expected state for $module in $sapi. Check for manual .ini overrides or PHP warnings."
        fi
        ;;
    *) fail 'Invalid PHP extension operation.' ;;
esac
