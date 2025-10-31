# Elastic Beanstalk Deployment Package Creator
# This script creates a ZIP file containing the JAR and configuration files

Write-Host "Creating Elastic Beanstalk deployment package..." -ForegroundColor Green

# Clean and build the project
Write-Host "`nBuilding the project..." -ForegroundColor Yellow
mvn clean package -DskipTests

if ($LASTEXITCODE -ne 0) {
    Write-Host "Build failed!" -ForegroundColor Red
    exit 1
}

# Get the JAR file
$jarFile = Get-ChildItem -Path "target" -Filter "copliot-backend-*.jar" -Exclude "*.original" | Select-Object -First 1

if (-not $jarFile) {
    Write-Host "JAR file not found!" -ForegroundColor Red
    exit 1
}

Write-Host "Found JAR: $($jarFile.Name)" -ForegroundColor Cyan

# Create deployment directory
$deployDir = "eb-deployment-temp"
if (Test-Path $deployDir) {
    Remove-Item -Recurse -Force $deployDir
}
New-Item -ItemType Directory -Path $deployDir | Out-Null

# Copy JAR file
Copy-Item $jarFile.FullName -Destination $deployDir

# Copy .platform directory if exists
if (Test-Path ".platform") {
    Copy-Item -Recurse ".platform" -Destination $deployDir
    Write-Host "Included .platform configuration" -ForegroundColor Cyan
}

# Copy .ebextensions directory if exists
if (Test-Path ".ebextensions") {
    Copy-Item -Recurse ".ebextensions" -Destination $deployDir
    Write-Host "Included .ebextensions configuration" -ForegroundColor Cyan
}

# Create ZIP file
$zipName = "copliot-backend-deployment.zip"
if (Test-Path $zipName) {
    Remove-Item $zipName
}

Write-Host "`nCreating ZIP package..." -ForegroundColor Yellow
Compress-Archive -Path "$deployDir\*" -DestinationPath $zipName

# Cleanup
Remove-Item -Recurse -Force $deployDir

# Show result
$zipSize = (Get-Item $zipName).Length / 1MB
Write-Host "`n✓ Deployment package created successfully!" -ForegroundColor Green
Write-Host "  File: $zipName" -ForegroundColor Cyan
Write-Host "  Size: $([math]::Round($zipSize, 2)) MB" -ForegroundColor Cyan
Write-Host "`nUpload this ZIP file to Elastic Beanstalk" -ForegroundColor Yellow
