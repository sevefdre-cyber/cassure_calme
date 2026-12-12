#!/bin/bash
cd "$(dirname "$0")"
exec java -jar gradle-wrapper.jar "$@"