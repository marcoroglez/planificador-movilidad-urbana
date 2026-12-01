[CmdletBinding(PositionalBinding = $false)]
param(
    [Parameter(Position = 0)]
    [string]$Red,
    [string]$Buscar,
    [string]$Origen,
    [string]$Destino,
    [string]$Criterio,
    [string]$Algoritmo,
    [string]$Perfil,
    [switch]$Aisladas,
    [switch]$Web,
    [ValidateRange(0, 65535)]
    [int]$Puerto = 8080,
    [switch]$Pruebas,
    [switch]$Desempeno
)

$ErrorActionPreference = 'Stop'

function Buscar-Jdk {
    $candidatos = @()
    if ($env:JAVA_HOME) {
        $candidatos += Join-Path $env:JAVA_HOME 'bin'
    }
    $enPath = Get-Command javac.exe -CommandType Application -All -ErrorAction SilentlyContinue
    foreach ($comando in $enPath) {
        $candidatos += Split-Path -Parent $comando.Source
    }
    $patron = Join-Path $env:USERPROFILE '.vscode\extensions\redhat.java-*\jre\*\bin'
    $incluidos = Get-Item -Path $patron -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending
    foreach ($carpeta in $incluidos) {
        $candidatos += $carpeta.FullName
    }
    foreach ($bin in ($candidatos | Select-Object -Unique)) {
        $compilador = Join-Path $bin 'javac.exe'
        $interprete = Join-Path $bin 'java.exe'
        if ((Test-Path -LiteralPath $compilador) -and (Test-Path -LiteralPath $interprete)) {
            $version = & $compilador -version
            if ($version -match 'javac\s+(\d+)' -and [int]$Matches[1] -ge 17) {
                return $bin
            }
        }
    }
    throw 'Se requiere un JDK 17 o superior. Revisa JAVA_HOME, la terminal de VS Code o la extension Red Hat Java.'
}

# Las consultas aceptan texto con espacios, pero cada valor debe tener contenido.
$opcionesTexto = 'Buscar', 'Origen', 'Destino', 'Criterio', 'Algoritmo', 'Perfil'
foreach ($opcion in (@('Red') + $opcionesTexto)) {
    if ($PSBoundParameters.ContainsKey($opcion) -and [string]::IsNullOrWhiteSpace($PSBoundParameters[$opcion])) {
        throw "Escribe un valor para -$opcion."
    }
}
if ($Pruebas -and ($Red -or $Buscar -or $Origen -or $Aisladas -or $Destino -or $Criterio -or $Algoritmo -or $Perfil -or $Web -or $Desempeno)) {
    throw 'Ejecuta -Pruebas por separado de las consultas de red.'
}
if ($Desempeno -and ($Buscar -or $Origen -or $Aisladas -or $Destino -or $Criterio -or $Algoritmo -or $Perfil -or $Web)) {
    throw 'El experimento de -Desempeno tiene sus propios viajes y perfiles.'
}
if ($PSBoundParameters.ContainsKey('Puerto') -and -not $Web) {
    throw 'Usa -Puerto junto con -Web.'
}
if ($Web -and ($Buscar -or $Origen -or $Aisladas -or $Destino -or $Criterio -or $Algoritmo -or $Perfil)) {
    throw 'Con -Web, elige el viaje en el navegador. Puedes especificar -Red y -Puerto al iniciar.'
}

# Si se proporciona -Red, su ruta relativa parte del directorio de la terminal.
if ($Red) {
    $Red = (Resolve-Path -LiteralPath $Red).Path
} else {
    $Red = Join-Path $PSScriptRoot 'datos\cdmx.json'
}

Push-Location -LiteralPath $PSScriptRoot
$codificacionAnterior = [Console]::OutputEncoding
try {
    [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
    $bin = Buscar-Jdk
    $jars = @(
        'lib\jackson-annotations-2.21.jar'
        'lib\jackson-core-2.21.9.jar'
        'lib\jackson-databind-2.21.9.jar'
    )
    foreach ($jar in $jars) {
        if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) {
            throw "Falta el archivo de Jackson: $jar"
        }
    }
    $bibliotecas = $jars -join ';'
    $clases = 'build\clases'
    $null = New-Item -Path $clases -ItemType Directory -Force
    $fuentes = @(Get-ChildItem -LiteralPath 'src\movilidad' -Filter '*.java' -File | ForEach-Object { $_.FullName })
    if ($Pruebas) {
        $suites = 'PruebasEtapa1', 'PruebasEtapa2', 'PruebasEtapa3', 'PruebasEtapa4',
            'PruebasTrafico', 'PruebasAlternativas', 'PruebasWebDinamica'
        foreach ($suite in $suites) { $fuentes += "pruebas\movilidad\$suite.java" }
    }
    if ($Desempeno) { $fuentes += 'pruebas\movilidad\MedicionDesempeno.java' }
    & (Join-Path $bin 'javac.exe') --release 17 -encoding UTF-8 -cp $bibliotecas -d $clases @fuentes
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $java = Join-Path $bin 'java.exe'
    $opcionesJava = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-cp', "$clases;$bibliotecas")
    if ($Pruebas) {
        foreach ($suite in $suites) {
            & $java @opcionesJava "movilidad.$suite"
            if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
        }
        exit 0
    }
    if ($Web) {
        & $java @opcionesJava movilidad.ServidorWeb $Red $Puerto
        exit $LASTEXITCODE
    }
    if ($Desempeno) {
        & $java @opcionesJava movilidad.MedicionDesempeno $Red
        exit $LASTEXITCODE
    }

    $argumentos = @($Red)
    foreach ($opcion in $opcionesTexto) {
        if ($PSBoundParameters.ContainsKey($opcion)) {
            $argumentos += ('--' + $opcion.ToLowerInvariant()), $PSBoundParameters[$opcion]
        }
    }
    if ($Aisladas) { $argumentos += '--aisladas' }
    & $java @opcionesJava movilidad.Main @argumentos
    exit $LASTEXITCODE
} finally {
    [Console]::OutputEncoding = $codificacionAnterior
    Pop-Location
}
