# Optional Python 2 shim + JDK 9 PATH helper for Android 10 AOSP builds
[ -f /etc/sra_env.sh ] && . /etc/sra_env.sh
case ":$PATH:" in
  *":$HOME/.py2shim:"*) ;;
  *) [ -d "$HOME/.py2shim" ] && export PATH="$HOME/.py2shim:$PATH" ;;
esac
case ":$PATH:" in
  *":${ROM_DIR:-$HOME/nusantara10}/prebuilts/jdk/jdk9/linux-x86/bin:"*) ;;
  *) [ -d "${ROM_DIR:-$HOME/nusantara10}/prebuilts/jdk/jdk9/linux-x86/bin" ] && export PATH="${ROM_DIR:-$HOME/nusantara10}/prebuilts/jdk/jdk9/linux-x86/bin:$PATH" ;;
esac
export BASH_ENV="${BASH_SOURCE[0]}"
