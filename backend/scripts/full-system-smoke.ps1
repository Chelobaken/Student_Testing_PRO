param(
    [string]$BaseUrl = 'http://localhost:8080'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Net.Http
$client = [System.Net.Http.HttpClient]::new()
$client.Timeout = [TimeSpan]::FromSeconds(120)

$expectedOps = New-Object 'System.Collections.Generic.HashSet[string]'
$hitOps = New-Object 'System.Collections.Generic.HashSet[string]'
$stepResults = New-Object System.Collections.ArrayList

function Assert-True {
    param(
        [bool]$Condition,
        [string]$Message
    )

    if (-not $Condition) {
        throw $Message
    }
}

function As-Array {
    param([object]$Value)

    if ($null -eq $Value) {
        Write-Output -NoEnumerate @()
        return
    }

    Write-Output -NoEnumerate @($Value)
}

function Convert-BodyToJson {
    param([object]$Body)

    if ($null -eq $Body) {
        return $null
    }

    return ($Body | ConvertTo-Json -Depth 32 -Compress)
}

function Invoke-HttpRequest {
    param(
        [string]$Method,
        [string]$Url,
        [hashtable]$Headers,
        [string]$JsonBody,
        [System.Net.Http.HttpContent]$Content
    )

    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Method.ToUpperInvariant()), $Url)
    if ($Headers) {
        foreach ($key in $Headers.Keys) {
            $null = $request.Headers.TryAddWithoutValidation($key, [string]$Headers[$key])
        }
    }

    $allowsBody = @('POST', 'PUT', 'PATCH') -contains $Method.ToUpperInvariant()
    if ($allowsBody) {
        if ($null -ne $Content) {
            $request.Content = $Content
        } elseif ($null -ne $JsonBody) {
            $request.Content = [System.Net.Http.StringContent]::new(
                $JsonBody,
                [System.Text.Encoding]::UTF8,
                'application/json'
            )
        }
    }

    $response = $client.SendAsync($request).GetAwaiter().GetResult()
    $text = if ($response.Content) {
        $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
    } else {
        ''
    }

    $mediaType = ''
    if ($response.Content -and $response.Content.Headers.ContentType) {
        $mediaType = $response.Content.Headers.ContentType.MediaType
    }

    $json = $null
    if ($text -and $mediaType -like '*json*') {
        try {
            $json = $text | ConvertFrom-Json
        } catch {
            $json = $null
        }
    }

    return [pscustomobject]@{
        StatusCode     = [int]$response.StatusCode
        Text           = $text
        Json           = $json
        Headers        = $response.Headers
        ContentHeaders = if ($response.Content) { $response.Content.Headers } else { $null }
    }
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$CanonicalPath,
        [string]$Path,
        [object]$Body,
        [string]$Token,
        [int[]]$ExpectedStatus = @(200)
    )

    $headers = @{ Accept = 'application/json' }
    if ($Token) {
        $headers.Authorization = "Bearer $Token"
    }

    $response = Invoke-HttpRequest `
        -Method $Method `
        -Url ($BaseUrl.TrimEnd('/') + $Path) `
        -Headers $headers `
        -JsonBody (Convert-BodyToJson $Body) `
        -Content $null

    if ($CanonicalPath.StartsWith('/api/v1/')) {
        $null = $hitOps.Add(('{0} {1}' -f $Method.ToUpperInvariant(), $CanonicalPath))
    }

    if ($ExpectedStatus -notcontains $response.StatusCode) {
        $preview = if ($response.Text.Length -gt 400) {
            $response.Text.Substring(0, 400)
        } else {
            $response.Text
        }
        throw ('{0} {1} returned {2}. Expected: {3}. Body: {4}' -f
            $Method.ToUpperInvariant(),
            $Path,
            $response.StatusCode,
            ($ExpectedStatus -join ', '),
            $preview)
    }

    if ($null -ne $response.Json) {
        return $response.Json
    }

    if ($response.Text) {
        return $response.Text
    }

    return $null
}

function Invoke-MultipartApi {
    param(
        [string]$CanonicalPath,
        [string]$Path,
        [hashtable]$Fields,
        [string]$FileFieldName,
        [string]$FilePath,
        [string]$FileContentType,
        [string]$Token,
        [int[]]$ExpectedStatus = @(200)
    )

    $headers = @{ Accept = 'application/json' }
    if ($Token) {
        $headers.Authorization = "Bearer $Token"
    }

    $content = [System.Net.Http.MultipartFormDataContent]::new()
    foreach ($field in $Fields.Keys) {
        $content.Add(
            [System.Net.Http.StringContent]::new([string]$Fields[$field]),
            $field
        )
    }

    $fileBytes = [System.IO.File]::ReadAllBytes($FilePath)
    $fileContent = [System.Net.Http.ByteArrayContent]::new($fileBytes)
    $fileContent.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($FileContentType)
    $content.Add($fileContent, $FileFieldName, [System.IO.Path]::GetFileName($FilePath))

    $response = Invoke-HttpRequest `
        -Method 'POST' `
        -Url ($BaseUrl.TrimEnd('/') + $Path) `
        -Headers $headers `
        -JsonBody $null `
        -Content $content

    if ($CanonicalPath.StartsWith('/api/v1/')) {
        $null = $hitOps.Add(('POST {0}' -f $CanonicalPath))
    }

    if ($ExpectedStatus -notcontains $response.StatusCode) {
        $preview = if ($response.Text.Length -gt 400) {
            $response.Text.Substring(0, 400)
        } else {
            $response.Text
        }
        throw ('POST {0} returned {1}. Expected: {2}. Body: {3}' -f
            $Path,
            $response.StatusCode,
            ($ExpectedStatus -join ', '),
            $preview)
    }

    if ($null -ne $response.Json) {
        return $response.Json
    }

    return $response.Text
}

function Run-Step {
    param(
        [string]$Name,
        [scriptblock]$Action
    )

    Write-Host ('==> {0}' -f $Name)
    $startedAt = Get-Date
    try {
        $result = & $Action
        $duration = [math]::Round(((Get-Date) - $startedAt).TotalSeconds, 2)
        $null = $stepResults.Add([pscustomobject]@{
            step    = $Name
            status  = 'ok'
            seconds = $duration
        })
        Write-Host ('OK  {0} ({1}s)' -f $Name, $duration)
        return $result
    } catch {
        $duration = [math]::Round(((Get-Date) - $startedAt).TotalSeconds, 2)
        $null = $stepResults.Add([pscustomobject]@{
            step    = $Name
            status  = 'failed'
            seconds = $duration
            error   = $_.Exception.Message
        })
        throw
    }
}

function Find-ItemByProperty {
    param(
        [object]$Items,
        [string]$PropertyName,
        [object]$ExpectedValue
    )

    foreach ($item in (As-Array $Items)) {
        if ($null -ne $item -and $item.$PropertyName -eq $ExpectedValue) {
            return $item
        }
    }

    return $null
}

function New-MinimalDocx {
    param(
        [string]$TargetPath,
        [string[]]$Paragraphs
    )

    Add-Type -AssemblyName System.IO.Compression.FileSystem

    $root = Join-Path ([System.IO.Path]::GetTempPath()) ('docx-' + [guid]::NewGuid().ToString('N'))
    $relsDir = Join-Path $root '_rels'
    $wordDir = Join-Path $root 'word'
    $wordRelsDir = Join-Path $wordDir '_rels'

    $null = New-Item -ItemType Directory -Force -Path $relsDir
    $null = New-Item -ItemType Directory -Force -Path $wordRelsDir

    $utf8 = [System.Text.UTF8Encoding]::new($false)

    $documentParagraphs = foreach ($paragraph in $Paragraphs) {
        $escaped = [System.Security.SecurityElement]::Escape($paragraph)
        "<w:p><w:r><w:t xml:space=`"preserve`">$escaped</w:t></w:r></w:p>"
    }

    $documentXml = @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $($documentParagraphs -join [Environment]::NewLine)
    <w:sectPr>
      <w:pgSz w:w="12240" w:h="15840" />
      <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0" />
    </w:sectPr>
  </w:body>
</w:document>
"@

    [System.IO.File]::WriteAllText((Join-Path $root '[Content_Types].xml'), @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml" />
  <Default Extension="xml" ContentType="application/xml" />
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml" />
</Types>
"@, $utf8)

    [System.IO.File]::WriteAllText((Join-Path $relsDir '.rels'), @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml" />
</Relationships>
"@, $utf8)

    [System.IO.File]::WriteAllText((Join-Path $wordDir 'document.xml'), $documentXml, $utf8)
    [System.IO.File]::WriteAllText((Join-Path $wordRelsDir 'document.xml.rels'), @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships" />
"@, $utf8)

    if (Assessment-Path $TargetPath) {
        Remove-Item $TargetPath -Force
    }

    [System.IO.Compression.ZipFile]::CreateFromDirectory($root, $TargetPath)
    Remove-Item $root -Recurse -Force
}

try {
    $suffix = Get-Date -Format 'yyyyMMddHHmmss'
    $planYear = [DateTime]::UtcNow.Year

    $state = [ordered]@{
        admin                = $null
        mentor              = $null
        employee              = $null
        registeredUser       = $null
        newPersonId          = $null
        newUserId            = $null
        customRoleId         = $null
        customPermissionId   = $null
        departmentId            = $null
        teamId              = $null
        skillId            = $null
        departmentMembershipId  = $null
        teamMembershipId    = $null
        skillMembershipId  = $null
        templateId           = $null
        versionId            = $null
        articleId            = $null
        loadTypeId           = $null
        skillLoadTypeId    = $null
        mentoringAssignmentId = $null
        enrollmentId         = $null
        articleAssignmentId  = $null
        assessmentId               = $null
        questionId           = $null
        correctOptionId      = $null
        wrongOptionId        = $null
        assessmentAssignmentId     = $null
        directAttemptId      = $null
        publicAttemptId      = $null
    }

    Run-Step 'Load OpenAPI and expected operations' {
        $openApi = Invoke-HttpRequest `
            -Method 'GET' `
            -Url ($BaseUrl.TrimEnd('/') + '/v3/api-docs') `
            -Headers @{ Accept = 'application/json' } `
            -JsonBody $null `
            -Content $null

        Assert-True ($openApi.StatusCode -eq 200) 'OpenAPI document is not available.'
        Assert-True ($null -ne $openApi.Json) 'OpenAPI response is not JSON.'

        foreach ($pathNode in $openApi.Json.paths.PSObject.Properties) {
            if (-not $pathNode.Name.StartsWith('/api/v1/')) {
                continue
            }
            foreach ($methodNode in $pathNode.Value.PSObject.Properties) {
                $null = $expectedOps.Add(('{0} {1}' -f $methodNode.Name.ToUpperInvariant(), $pathNode.Name))
            }
        }

        Assert-True ($expectedOps.Count -gt 0) 'No versioned API operations were discovered in OpenAPI.'
    }

    Run-Step 'Page availability and unauthenticated checks' {
        $loginPage = Invoke-HttpRequest -Method 'GET' -Url ($BaseUrl.TrimEnd('/') + '/login.html') -Headers @{} -JsonBody $null -Content $null
        $swaggerPage = Invoke-HttpRequest -Method 'GET' -Url ($BaseUrl.TrimEnd('/') + '/swagger-ui.html') -Headers @{} -JsonBody $null -Content $null
        Assert-True ($loginPage.StatusCode -eq 200) 'login.html is not available.'
        Assert-True ($swaggerPage.StatusCode -eq 200) 'swagger-ui.html is not available.'

        $null = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/status' -Path '/api/v1/status' -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/status/readiness' -Path '/api/v1/status/readiness' -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/me' -Path '/api/v1/users/me' -ExpectedStatus @(401, 403)
        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = 'mentor'
            password = 'wrong-password'
        } -ExpectedStatus @(401, 403)
    }

    Run-Step 'Authenticate seeded users and inspect current profiles' {
        $state.admin = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = 'admin'
            password = 'admin123'
        } -ExpectedStatus @(200)
        $state.mentor = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = 'mentor'
            password = 'mentor1'
        } -ExpectedStatus @(200)
        $state.employee = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = 'employee'
            password = 'employee1'
        } -ExpectedStatus @(200)

        $adminMe = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/auth/me' -Path '/api/v1/auth/me' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $mentorMe = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/auth/me' -Path '/api/v1/auth/me' -Token $state.mentor.accessToken -ExpectedStatus @(200)
        $employeeMe = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/auth/me' -Path '/api/v1/auth/me' -Token $state.employee.accessToken -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/status' -Path '/api/v1/status' -Token $state.admin.accessToken -ExpectedStatus @(200)

        $adminProfile = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/me' -Path '/api/v1/users/me' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $mentorProfile = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/me' -Path '/api/v1/users/me' -Token $state.mentor.accessToken -ExpectedStatus @(200)
        $employeeProfile = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/me' -Path '/api/v1/users/me' -Token $state.employee.accessToken -ExpectedStatus @(200)

        Assert-True ($adminMe.login -eq 'admin') 'Admin auth/me returned unexpected login.'
        Assert-True ($mentorMe.login -eq 'mentor') 'Mentor auth/me returned unexpected login.'
        Assert-True ($employeeMe.login -eq 'employee') 'Employee auth/me returned unexpected login.'
        Assert-True ($adminProfile.personId -gt 0) 'Admin profile does not have a personId.'
        Assert-True ($mentorProfile.personId -gt 0) 'Mentor profile does not have a personId.'
        Assert-True ($employeeProfile.personId -gt 0) 'Employee profile does not have a personId.'

        $state.admin | Add-Member -NotePropertyName personId -NotePropertyValue $adminProfile.personId
        $state.mentor | Add-Member -NotePropertyName personId -NotePropertyValue $mentorProfile.personId
        $state.employee | Add-Member -NotePropertyName personId -NotePropertyValue $employeeProfile.personId
    }

    Run-Step 'Roles, permissions, person management, registration, refresh, revoke, user activation and assignments' {
        $permissionName = ('smoke.permission.{0}' -f $suffix)
        $roleName = ('SMOKE_ROLE_{0}' -f $suffix)
        $personEmail = ('smoke.user.{0}@example.local' -f $suffix)
        $newLogin = ('smoke_user_{0}' -f $suffix)
        $password1 = ('SmokePass{0}!' -f $suffix.Substring($suffix.Length - 6))
        $password2 = ('SmokePass{0}?x' -f $suffix.Substring($suffix.Length - 6))

        $existingRoles = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/roles' -Path '/api/v1/roles' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $existingPermissions = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/roles/permissions' -Path '/api/v1/roles/permissions' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $existingRoles).Count -gt 0) 'Roles list is empty.'
        Assert-True ((As-Array $existingPermissions).Count -gt 0) 'Permissions list is empty.'

        $createdPermission = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/roles/permissions' -Path '/api/v1/roles/permissions' -Token $state.admin.accessToken -Body @{
            name        = $permissionName
            description = 'Smoke assessment permission'
        } -ExpectedStatus @(200, 201)
        $state.customPermissionId = $createdPermission.id
        Assert-True ($state.customPermissionId -gt 0) 'Permission was not created.'

        $createdRole = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/roles' -Path '/api/v1/roles' -Token $state.admin.accessToken -Body @{
            name        = $roleName
            description = 'Smoke assessment role'
        } -ExpectedStatus @(200, 201)
        $state.customRoleId = $createdRole.id
        Assert-True ($state.customRoleId -gt 0) 'Role was not created.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/roles/{id}/permissions' -Path ('/api/v1/roles/{0}/permissions' -f $state.customRoleId) -Token $state.admin.accessToken -Body @{
            permissionIds = @($state.customPermissionId)
        } -ExpectedStatus @(200)

        $createdPerson = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/users/people' -Path '/api/v1/users/people' -Token $state.admin.accessToken -Body @{
            firstName   = 'Smoke'
            lastName    = 'User'
            dateOfBirth = '2001-02-03'
            email       = $personEmail
            phone       = '+1999000' + $suffix.Substring($suffix.Length - 4)
        } -ExpectedStatus @(200, 201)
        $state.newPersonId = $createdPerson.id
        Assert-True ($state.newPersonId -gt 0) 'Person was not created.'

        $personById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/people/{personId}' -Path ('/api/v1/users/people/{0}' -f $state.newPersonId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($personById.email -eq $personEmail) 'Created person lookup returned unexpected data.'

        $updatedPerson = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/users/people/{personId}' -Path ('/api/v1/users/people/{0}' -f $state.newPersonId) -Token $state.admin.accessToken -Body @{
            firstName   = 'Smoke'
            lastName    = 'User Updated'
            dateOfBirth = '2001-02-03'
            email       = $personEmail
            phone       = '+1999000' + $suffix.Substring($suffix.Length - 4)
        } -ExpectedStatus @(200)
        Assert-True ($updatedPerson.lastName -eq 'User Updated') 'Person update did not persist.'

        $people = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/people' -Path '/api/v1/users/people' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $people -PropertyName 'id' -ExpectedValue $state.newPersonId)) 'Created person is missing from people list.'

        $state.registeredUser = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/register' -Path '/api/v1/auth/register' -Body @{
            login    = $newLogin
            password = $password1
            personId = $state.newPersonId
        } -ExpectedStatus @(201)
        Assert-True ([string]::IsNullOrWhiteSpace($state.registeredUser.accessToken) -eq $false) 'Registration did not return accessToken.'

        $registeredCurrent = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/auth/me' -Path '/api/v1/auth/me' -Token $state.registeredUser.accessToken -ExpectedStatus @(200)
        Assert-True ($registeredCurrent.login -eq $newLogin) 'Registered user auth/me returned unexpected login.'

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/change-password' -Path '/api/v1/auth/change-password' -Token $state.registeredUser.accessToken -Body @{
            currentPassword = $password1
            newPassword     = $password2
        } -ExpectedStatus @(204)

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = $newLogin
            password = $password1
        } -ExpectedStatus @(401, 403)

        $state.registeredUser = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = $newLogin
            password = $password2
        } -ExpectedStatus @(200)

        $refreshedTokens = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/refresh' -Path '/api/v1/auth/refresh' -Body @{
            refreshToken = $state.registeredUser.refreshToken
        } -ExpectedStatus @(200)
        Assert-True ([string]::IsNullOrWhiteSpace($refreshedTokens.refreshToken) -eq $false) 'Refresh did not return refreshToken.'

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/revoke' -Path '/api/v1/auth/revoke' -Token $refreshedTokens.accessToken -Body @{
            refreshToken = $refreshedTokens.refreshToken
        } -ExpectedStatus @(204)

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/refresh' -Path '/api/v1/auth/refresh' -Body @{
            refreshToken = $refreshedTokens.refreshToken
        } -ExpectedStatus @(400, 401, 403)

        $users = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users' -Path '/api/v1/users' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $newUser = Find-ItemByProperty -Items $users -PropertyName 'login' -ExpectedValue $newLogin
        Assert-True ($null -ne $newUser) 'Registered user is missing from users list.'
        $state.newUserId = $newUser.id

        $userById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/users/{id}' -Path ('/api/v1/users/{0}' -f $state.newUserId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($userById.login -eq $newLogin) 'User lookup returned unexpected login.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/users/{id}/active' -Path ('/api/v1/users/{0}/active' -f $state.newUserId) -Token $state.admin.accessToken -Body @{
            active = $false
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = $newLogin
            password = $password2
        } -ExpectedStatus @(401, 403)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/users/{id}/active' -Path ('/api/v1/users/{0}/active' -f $state.newUserId) -Token $state.admin.accessToken -Body @{
            active = $true
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/users/{id}/roles' -Path ('/api/v1/users/{0}/roles' -f $state.newUserId) -Token $state.admin.accessToken -Body @{
            roleIds = @($state.customRoleId)
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/users/{id}/permissions' -Path ('/api/v1/users/{0}/permissions' -f $state.newUserId) -Token $state.admin.accessToken -Body @{
            permissionIds = @($state.customPermissionId)
        } -ExpectedStatus @(200)

        $state.registeredUser = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/auth/login' -Path '/api/v1/auth/login' -Body @{
            login    = $newLogin
            password = $password2
        } -ExpectedStatus @(200)
    }

    Run-Step 'Reference data CRUD: departments, teams, skills, templates, versions, articles' {
        $department = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/departments' -Path '/api/v1/departments' -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Department ' + $suffix)
            code        = ('FAC' + $suffix)
            description = 'Smoke department'
        } -ExpectedStatus @(200, 201)
        $state.departmentId = $department.id

        $throwawayDepartment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/departments' -Path '/api/v1/departments' -Token $state.admin.accessToken -Body @{
            name        = ('Throwaway Department ' + $suffix)
            code        = ('TF' + $suffix)
            description = 'Throwaway department'
        } -ExpectedStatus @(200, 201)

        $allDepartments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/departments' -Path '/api/v1/departments' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $allDepartments -PropertyName 'id' -ExpectedValue $state.departmentId)) 'Department is missing from departments list.'

        $departmentById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/departments/{id}' -Path ('/api/v1/departments/{0}' -f $state.departmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($departmentById.id -eq $state.departmentId) 'Department lookup returned wrong entity.'

        $updatedDepartment = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/departments/{id}' -Path ('/api/v1/departments/{0}' -f $state.departmentId) -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Department Updated ' + $suffix)
            code        = ('FAC' + $suffix)
            description = 'Smoke department updated'
        } -ExpectedStatus @(200)
        Assert-True ($updatedDepartment.name -like 'Smoke Department Updated*') 'Department update did not persist.'

        $team = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/teams' -Path '/api/v1/teams' -Token $state.admin.accessToken -Body @{
            name      = ('Smoke Team ' + $suffix)
            code      = ('GRP' + $suffix)
            departmentId = $state.departmentId
        } -ExpectedStatus @(200, 201)
        $state.teamId = $team.id

        $throwawayTeam = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/teams' -Path '/api/v1/teams' -Token $state.admin.accessToken -Body @{
            name      = ('Throwaway Team ' + $suffix)
            code      = ('TGR' + $suffix)
            departmentId = $throwawayDepartment.id
        } -ExpectedStatus @(200, 201)

        $allTeams = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/teams' -Path '/api/v1/teams' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $allTeams -PropertyName 'id' -ExpectedValue $state.teamId)) 'Team is missing from teams list.'

        $teamById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/teams/{id}' -Path ('/api/v1/teams/{0}' -f $state.teamId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($teamById.id -eq $state.teamId) 'Team lookup returned wrong entity.'

        $updatedTeam = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/teams/{id}' -Path ('/api/v1/teams/{0}' -f $state.teamId) -Token $state.admin.accessToken -Body @{
            name      = ('Smoke Team Updated ' + $suffix)
            code      = ('GRP' + $suffix)
            departmentId = $state.departmentId
        } -ExpectedStatus @(200)
        Assert-True ($updatedTeam.name -like 'Smoke Team Updated*') 'Team update did not persist.'

        $skill = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/skills' -Path '/api/v1/skills' -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Skill ' + $suffix)
            description = 'Smoke skill'
        } -ExpectedStatus @(200, 201)
        $state.skillId = $skill.id

        $throwawaySkill = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/skills' -Path '/api/v1/skills' -Token $state.admin.accessToken -Body @{
            name        = ('Throwaway Skill ' + $suffix)
            description = 'Throwaway skill'
        } -ExpectedStatus @(200, 201)

        $allSkills = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/skills' -Path '/api/v1/skills' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $allSkills -PropertyName 'id' -ExpectedValue $state.skillId)) 'Skill is missing from skills list.'

        $skillById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/skills/{id}' -Path ('/api/v1/skills/{0}' -f $state.skillId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($skillById.id -eq $state.skillId) 'Skill lookup returned wrong entity.'

        $updatedSkill = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/skills/{id}' -Path ('/api/v1/skills/{0}' -f $state.skillId) -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Skill Updated ' + $suffix)
            description = 'Smoke skill updated'
        } -ExpectedStatus @(200)
        Assert-True ($updatedSkill.name -like 'Smoke Skill Updated*') 'Skill update did not persist.'

        $null = Invoke-Api -Method 'DELETE' -CanonicalPath '/api/v1/teams/{id}' -Path ('/api/v1/teams/{0}' -f $throwawayTeam.id) -Token $state.admin.accessToken -ExpectedStatus @(204)
        $null = Invoke-Api -Method 'DELETE' -CanonicalPath '/api/v1/departments/{id}' -Path ('/api/v1/departments/{0}' -f $throwawayDepartment.id) -Token $state.admin.accessToken -ExpectedStatus @(204)
        $null = Invoke-Api -Method 'DELETE' -CanonicalPath '/api/v1/skills/{id}' -Path ('/api/v1/skills/{0}' -f $throwawaySkill.id) -Token $state.admin.accessToken -ExpectedStatus @(204)

        $template = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/courses/templates' -Path '/api/v1/courses/templates' -Token $state.admin.accessToken -Body @{
            skillId      = $state.skillId
            authorPersonId = $state.mentor.personId
            name           = ('Smoke Course ' + $suffix)
            publicVisible  = $true
        } -ExpectedStatus @(200, 201)
        $state.templateId = $template.id

        $templateToDelete = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/courses/templates' -Path '/api/v1/courses/templates' -Token $state.admin.accessToken -Body @{
            skillId      = $state.skillId
            authorPersonId = $state.mentor.personId
            name           = ('Throwaway Course ' + $suffix)
            publicVisible  = $false
        } -ExpectedStatus @(200, 201)

        $templateList = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/courses/templates' -Path ('/api/v1/courses/templates?skillId={0}&authorPersonId={1}' -f $state.skillId, $state.mentor.personId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $templateList -PropertyName 'id' -ExpectedValue $state.templateId)) 'Template is missing from templates list.'

        $templateById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/courses/templates/{templateId}' -Path ('/api/v1/courses/templates/{0}' -f $state.templateId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($templateById.id -eq $state.templateId) 'Template lookup returned wrong entity.'

        $updatedTemplate = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/courses/templates/{templateId}' -Path ('/api/v1/courses/templates/{0}' -f $state.templateId) -Token $state.admin.accessToken -Body @{
            skillId      = $state.skillId
            authorPersonId = $state.mentor.personId
            name           = ('Smoke Course Updated ' + $suffix)
            publicVisible  = $true
        } -ExpectedStatus @(200)
        Assert-True ($updatedTemplate.name -like 'Smoke Course Updated*') 'Template update did not persist.'

        $null = Invoke-Api -Method 'DELETE' -CanonicalPath '/api/v1/courses/templates/{templateId}' -Path ('/api/v1/courses/templates/{0}' -f $templateToDelete.id) -Token $state.admin.accessToken -ExpectedStatus @(204)

        $version = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/courses/templates/{templateId}/versions' -Path ('/api/v1/courses/templates/{0}/versions' -f $state.templateId) -Token $state.admin.accessToken -Body @{
            versionNumber       = 1
            title               = ('Smoke Version ' + $suffix)
            description         = 'Smoke course version'
            createdByPersonId   = $state.mentor.personId
            published           = $false
            publishedByPersonId = $null
            changeNotes         = 'Initial version'
        } -ExpectedStatus @(200, 201)
        $state.versionId = $version.id

        $versionList = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/courses/templates/{templateId}/versions' -Path ('/api/v1/courses/templates/{0}/versions' -f $state.templateId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $versionList -PropertyName 'id' -ExpectedValue $state.versionId)) 'Version is missing from versions list.'

        $versionById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/courses/versions/{versionId}' -Path ('/api/v1/courses/versions/{0}' -f $state.versionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($versionById.id -eq $state.versionId) 'Version lookup returned wrong entity.'

        $updatedVersion = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/courses/versions/{versionId}' -Path ('/api/v1/courses/versions/{0}' -f $state.versionId) -Token $state.admin.accessToken -Body @{
            versionNumber     = 1
            title             = ('Smoke Version Updated ' + $suffix)
            description       = 'Smoke course version updated'
            createdByPersonId = $state.mentor.personId
            changeNotes       = 'Updated version'
        } -ExpectedStatus @(200)
        Assert-True ($updatedVersion.title -like 'Smoke Version Updated*') 'Version update did not persist.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/courses/versions/{versionId}/publish' -Path ('/api/v1/courses/versions/{0}/publish' -f $state.versionId) -Token $state.admin.accessToken -Body @{
            publishedByPersonId = $state.mentor.personId
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/courses/versions/{versionId}/unpublish' -Path ('/api/v1/courses/versions/{0}/unpublish' -f $state.versionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/courses/versions/{versionId}/publish' -Path ('/api/v1/courses/versions/{0}/publish' -f $state.versionId) -Token $state.admin.accessToken -Body @{
            publishedByPersonId = $state.mentor.personId
        } -ExpectedStatus @(200)

        $article = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/articles' -Path '/api/v1/articles' -Token $state.admin.accessToken -Body @{
            courseVersionId  = $state.versionId
            ordinal          = 1
            title            = ('Smoke Article ' + $suffix)
            description      = 'Smoke article'
            contentFolderKey = ('smoke-content-' + $suffix)
            publicVisible    = $true
        } -ExpectedStatus @(200, 201)
        $state.articleId = $article.id

        $extraArticle = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/articles' -Path '/api/v1/articles' -Token $state.admin.accessToken -Body @{
            courseVersionId  = $state.versionId
            ordinal          = 2
            title            = ('Extra Article ' + $suffix)
            description      = 'Extra article'
            contentFolderKey = ('extra-content-' + $suffix)
            publicVisible    = $false
        } -ExpectedStatus @(200, 201)

        $articleList = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/articles' -Path ('/api/v1/articles?courseVersionId={0}' -f $state.versionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $articleList -PropertyName 'id' -ExpectedValue $state.articleId)) 'Article is missing from articles list.'

        $articleById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/articles/{id}' -Path ('/api/v1/articles/{0}' -f $state.articleId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($articleById.id -eq $state.articleId) 'Article lookup returned wrong entity.'

        $updatedArticle = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/articles/{id}' -Path ('/api/v1/articles/{0}' -f $state.articleId) -Token $state.admin.accessToken -Body @{
            courseVersionId  = $state.versionId
            ordinal          = 1
            title            = ('Smoke Article Updated ' + $suffix)
            description      = 'Smoke article updated'
            contentFolderKey = ('smoke-content-' + $suffix + '-updated')
            publicVisible    = $true
        } -ExpectedStatus @(200)
        Assert-True ($updatedArticle.title -like 'Smoke Article Updated*') 'Article update did not persist.'

        $null = Invoke-Api -Method 'DELETE' -CanonicalPath '/api/v1/articles/{id}' -Path ('/api/v1/articles/{0}' -f $extraArticle.id) -Token $state.admin.accessToken -ExpectedStatus @(204)
    }

    Run-Step 'Membership CRUD for departments, teams and skills' {
        $departmentMemberships = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/departments' -Path '/api/v1/memberships/departments?activeOnly=true' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $null = As-Array $departmentMemberships

        $departmentMembership = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/memberships/departments/{departmentId}' -Path ('/api/v1/memberships/departments/{0}' -f $state.departmentId) -Token $state.admin.accessToken -Body @{
            personId = $state.employee.personId
            role     = 1
            notes    = 'Smoke department membership'
        } -ExpectedStatus @(200, 201)
        $state.departmentMembershipId = $departmentMembership.id

        $departmentMembershipsByDepartment = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/departments/{departmentId}' -Path ('/api/v1/memberships/departments/{0}?activeOnly=true' -f $state.departmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $departmentMembershipsByDepartment -PropertyName 'id' -ExpectedValue $state.departmentMembershipId)) 'Department membership is missing from department membership list.'

        $departmentMembershipById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/departments/memberships/{membershipId}' -Path ('/api/v1/memberships/departments/memberships/{0}' -f $state.departmentMembershipId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($departmentMembershipById.id -eq $state.departmentMembershipId) 'Department membership lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/departments/memberships/{membershipId}' -Path ('/api/v1/memberships/departments/memberships/{0}' -f $state.departmentMembershipId) -Token $state.admin.accessToken -Body @{
            status = 2
            notes  = 'Department membership paused'
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/departments/memberships/{membershipId}/status' -Path ('/api/v1/memberships/departments/memberships/{0}/status' -f $state.departmentMembershipId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $teamMemberships = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/teams' -Path '/api/v1/memberships/teams?activeOnly=true' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $null = As-Array $teamMemberships

        $teamMembership = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/memberships/teams/{teamId}' -Path ('/api/v1/memberships/teams/{0}' -f $state.teamId) -Token $state.admin.accessToken -Body @{
            personId = $state.employee.personId
            role     = 1
            notes    = 'Smoke team membership'
        } -ExpectedStatus @(200, 201)
        $state.teamMembershipId = $teamMembership.id

        $teamMembershipsByTeam = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/teams/{teamId}' -Path ('/api/v1/memberships/teams/{0}?activeOnly=true' -f $state.teamId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $teamMembershipsByTeam -PropertyName 'id' -ExpectedValue $state.teamMembershipId)) 'Team membership is missing from team membership list.'

        $teamMembershipById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/teams/memberships/{membershipId}' -Path ('/api/v1/memberships/teams/memberships/{0}' -f $state.teamMembershipId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($teamMembershipById.id -eq $state.teamMembershipId) 'Team membership lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/teams/memberships/{membershipId}' -Path ('/api/v1/memberships/teams/memberships/{0}' -f $state.teamMembershipId) -Token $state.admin.accessToken -Body @{
            status = 2
            notes  = 'Team membership paused'
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/teams/memberships/{membershipId}/status' -Path ('/api/v1/memberships/teams/memberships/{0}/status' -f $state.teamMembershipId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $skillMemberships = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/skills' -Path '/api/v1/memberships/skills?activeOnly=true' -Token $state.admin.accessToken -ExpectedStatus @(200)
        $null = As-Array $skillMemberships

        $skillMembership = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/memberships/skills/{skillId}' -Path ('/api/v1/memberships/skills/{0}' -f $state.skillId) -Token $state.admin.accessToken -Body @{
            personId = $state.mentor.personId
            role     = 1
            notes    = 'Smoke skill membership'
        } -ExpectedStatus @(200, 201)
        $state.skillMembershipId = $skillMembership.id

        $skillMembershipsBySkill = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/skills/{skillId}' -Path ('/api/v1/memberships/skills/{0}?activeOnly=true' -f $state.skillId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $skillMembershipsBySkill -PropertyName 'id' -ExpectedValue $state.skillMembershipId)) 'Skill membership is missing from skill membership list.'

        $skillMembershipById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/memberships/skills/memberships/{membershipId}' -Path ('/api/v1/memberships/skills/memberships/{0}' -f $state.skillMembershipId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($skillMembershipById.id -eq $state.skillMembershipId) 'Skill membership lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/skills/memberships/{membershipId}' -Path ('/api/v1/memberships/skills/memberships/{0}' -f $state.skillMembershipId) -Token $state.admin.accessToken -Body @{
            status = 2
            notes  = 'Skill membership paused'
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/memberships/skills/memberships/{membershipId}/status' -Path ('/api/v1/memberships/skills/memberships/{0}/status' -f $state.skillMembershipId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)
    }

    Run-Step 'Mentoring load, skill-load-type, assignment, enrollment, article assignment and progress' {
        $loadTypes = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/load-types' -Path '/api/v1/mentoring/load-types' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $loadTypes).Count -gt 0) 'Load types list is empty.'

        $loadType = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/load-types' -Path '/api/v1/mentoring/load-types' -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Load Type ' + $suffix)
            description = 'Smoke load type'
        } -ExpectedStatus @(200, 201)
        $state.loadTypeId = $loadType.id

        $loadTypeById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/load-types/{loadTypeId}' -Path ('/api/v1/mentoring/load-types/{0}' -f $state.loadTypeId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($loadTypeById.id -eq $state.loadTypeId) 'Load type lookup returned wrong entity.'

        $updatedLoadType = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/load-types/{loadTypeId}' -Path ('/api/v1/mentoring/load-types/{0}' -f $state.loadTypeId) -Token $state.admin.accessToken -Body @{
            name        = ('Smoke Load Type Updated ' + $suffix)
            description = 'Smoke load type updated'
        } -ExpectedStatus @(200)
        Assert-True ($updatedLoadType.name -like 'Smoke Load Type Updated*') 'Load type update did not persist.'

        $skillLoadType = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/skill-memberships/{skillMembershipId}/load-types' -Path ('/api/v1/mentoring/skill-memberships/{0}/load-types' -f $state.skillMembershipId) -Token $state.admin.accessToken -Body @{
            mentoringLoadTypeId = $state.loadTypeId
            notes              = 'Smoke skill load type'
        } -ExpectedStatus @(200, 201)
        $state.skillLoadTypeId = $skillLoadType.id

        $skillLoadTypes = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/skill-load-types' -Path ('/api/v1/mentoring/skill-load-types?skillMembershipId={0}&mentoringLoadTypeId={1}' -f $state.skillMembershipId, $state.loadTypeId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $skillLoadTypes -PropertyName 'id' -ExpectedValue $state.skillLoadTypeId)) 'Skill load type is missing from skill-load-types list.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/skill-load-types/{skillLoadTypeId}' -Path ('/api/v1/mentoring/skill-load-types/{0}' -f $state.skillLoadTypeId) -Token $state.admin.accessToken -Body @{
            status = 2
            notes  = 'Skill load type paused'
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/skill-load-types/{skillLoadTypeId}/status' -Path ('/api/v1/mentoring/skill-load-types/{0}/status' -f $state.skillLoadTypeId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $mentoringAssignment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/assignments' -Path '/api/v1/mentoring/assignments' -Token $state.admin.accessToken -Body @{
            skillMembershipId = $state.skillMembershipId
            teamId             = $state.teamId
            loadTypeId          = $state.loadTypeId
            courseVersionId     = $state.versionId
            period            = 1
            planYear        = $planYear
            hoursPerWeek        = 2.5
            status              = 1
            notes               = 'Smoke mentoring assignment'
        } -ExpectedStatus @(200, 201)
        $state.mentoringAssignmentId = $mentoringAssignment.id

        $mentoringAssignments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/assignments' -Path ('/api/v1/mentoring/assignments?teamId={0}&skillMembershipId={1}&courseVersionId={2}&loadTypeId={3}' -f $state.teamId, $state.skillMembershipId, $state.versionId, $state.loadTypeId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentoringAssignments -PropertyName 'id' -ExpectedValue $state.mentoringAssignmentId)) 'Mentoring assignment is missing from assignments list.'

        $assignmentById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/assignments/{id}' -Path ('/api/v1/mentoring/assignments/{0}' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($assignmentById.id -eq $state.mentoringAssignmentId) 'Mentoring assignment lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/assignments/{assignmentId}' -Path ('/api/v1/mentoring/assignments/{0}' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -Body @{
            skillMembershipId = $state.skillMembershipId
            teamId             = $state.teamId
            loadTypeId          = $state.loadTypeId
            courseVersionId     = $state.versionId
            period            = 1
            planYear        = $planYear
            hoursPerWeek        = 3.0
            status              = 1
            notes               = 'Smoke mentoring assignment updated'
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/assignments/{assignmentId}/status' -Path ('/api/v1/mentoring/assignments/{0}/status' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/assignments/{assignmentId}/status' -Path ('/api/v1/mentoring/assignments/{0}/status' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $enrollment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/assignments/{assignmentId}/enrollments' -Path ('/api/v1/mentoring/assignments/{0}/enrollments' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -Body @{
            teamMembershipId = $state.teamMembershipId
            status            = 1
        } -ExpectedStatus @(200, 201)
        $state.enrollmentId = $enrollment.id

        $enrollments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/enrollments' -Path ('/api/v1/mentoring/enrollments?mentoringAssignmentId={0}&teamMembershipId={1}&teamId={2}' -f $state.mentoringAssignmentId, $state.teamMembershipId, $state.teamId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $enrollments -PropertyName 'id' -ExpectedValue $state.enrollmentId)) 'Enrollment is missing from enrollments list.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/enrollments/{enrollmentId}/status' -Path ('/api/v1/mentoring/enrollments/{0}/status' -f $state.enrollmentId) -Token $state.admin.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/enrollments/{enrollmentId}/status' -Path ('/api/v1/mentoring/enrollments/{0}/status' -f $state.enrollmentId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $now = [DateTime]::UtcNow
        $articleAssignment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/assignments/{assignmentId}/article-assignments' -Path ('/api/v1/mentoring/assignments/{0}/article-assignments' -f $state.mentoringAssignmentId) -Token $state.admin.accessToken -Body @{
            courseArticleId    = $state.articleId
            availableFromUtc   = $now.AddHours(-1).ToString('o')
            dueToUtc           = $now.AddDays(7).ToString('o')
            closedAtUtc        = $null
            required           = $true
            minProgressPercent = 80
            status             = 1
        } -ExpectedStatus @(200, 201)
        $state.articleAssignmentId = $articleAssignment.id

        $articleAssignments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/article-assignments' -Path ('/api/v1/mentoring/article-assignments?mentoringAssignmentId={0}&courseArticleId={1}' -f $state.mentoringAssignmentId, $state.articleId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $articleAssignments -PropertyName 'id' -ExpectedValue $state.articleAssignmentId)) 'Article assignment is missing from article-assignments list.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/article-assignments/{articleAssignmentId}' -Path ('/api/v1/mentoring/article-assignments/{0}' -f $state.articleAssignmentId) -Token $state.admin.accessToken -Body @{
            courseArticleId    = $state.articleId
            availableFromUtc   = $now.AddHours(-2).ToString('o')
            dueToUtc           = $now.AddDays(8).ToString('o')
            closedAtUtc        = $null
            required           = $true
            minProgressPercent = 75
            status             = 1
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/article-assignments/{articleAssignmentId}/status' -Path ('/api/v1/mentoring/article-assignments/{0}/status' -f $state.articleAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/mentoring/article-assignments/{articleAssignmentId}/status' -Path ('/api/v1/mentoring/article-assignments/{0}/status' -f $state.articleAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)

        $progress = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/mentoring/article-assignments/{articleAssignmentId}/progress' -Path ('/api/v1/mentoring/article-assignments/{0}/progress' -f $state.articleAssignmentId) -Token $state.admin.accessToken -Body @{
            mentoringAssignmentEnrollmentId = $state.enrollmentId
            progressPercent                = 100
            status                         = 2
            completionSource               = 1
            completedByPersonId            = $state.employee.personId
            lastPositionSeconds            = 600
            timeSpentSeconds               = 900
        } -ExpectedStatus @(200, 201)
        Assert-True ($progress.id -gt 0) 'Article progress was not created.'

        $progressRows = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/mentoring/article-progress' -Path ('/api/v1/mentoring/article-progress?articleAssignmentId={0}&mentoringAssignmentEnrollmentId={1}' -f $state.articleAssignmentId, $state.enrollmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $progressRows).Count -ge 1) 'Article progress list is empty.'
    }

    Run-Step 'Tests, questions, options, import, assignments, attempts, responses and completion' {
        $assessment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments' -Path '/api/v1/assessments' -Token $state.admin.accessToken -Body @{
            title           = ('Smoke Assessment ' + $suffix)
            description     = 'Smoke assessment'
            duration        = $null
            attemptsAllowed = 5
            questionCount   = 1
            selectionRules  = @()
        } -ExpectedStatus @(200, 201)
        $state.assessmentId = $assessment.id

        $assessments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments' -Path '/api/v1/assessments' -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $assessments -PropertyName 'id' -ExpectedValue $state.assessmentId)) 'Assessment is missing from assessments list.'

        $assessmentById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/{id}' -Path ('/api/v1/assessments/{0}' -f $state.assessmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($assessmentById.id -eq $state.assessmentId) 'Assessment lookup returned wrong entity.'

        $updatedAssessment = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/assessments/{id}' -Path ('/api/v1/assessments/{0}' -f $state.assessmentId) -Token $state.admin.accessToken -Body @{
            title           = ('Smoke Assessment Updated ' + $suffix)
            description     = 'Smoke assessment updated'
            duration        = $null
            attemptsAllowed = 5
            questionCount   = 1
            selectionRules  = @()
        } -ExpectedStatus @(200)
        Assert-True ($updatedAssessment.title -like 'Smoke Assessment Updated*') 'Assessment update did not persist.'

        $question = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/questions' -Path '/api/v1/questions' -Token $state.admin.accessToken -Body @{
            assessmentId          = $state.assessmentId
            courseArticleId = $state.articleId
            type            = 2
            question        = 'Which answer is correct?'
            points          = 2
            ordinal         = 1
            correctAnswer   = $null
        } -ExpectedStatus @(200, 201)
        $state.questionId = $question.id

        $questionList = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/questions' -Path ('/api/v1/questions?assessmentId={0}' -f $state.assessmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $questionList -PropertyName 'id' -ExpectedValue $state.questionId)) 'Question is missing from questions list.'

        $questionById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/questions/{questionId}' -Path ('/api/v1/questions/{0}' -f $state.questionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($questionById.id -eq $state.questionId) 'Question lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/questions/{questionId}' -Path ('/api/v1/questions/{0}' -f $state.questionId) -Token $state.admin.accessToken -Body @{
            courseArticleId = $state.articleId
            type            = 2
            question        = 'Which answer is correct now?'
            points          = 2
            ordinal         = 1
            correctAnswer   = $null
            active          = $true
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/questions/{questionId}/active' -Path ('/api/v1/questions/{0}/active' -f $state.questionId) -Token $state.admin.accessToken -Body @{
            active = $true
        } -ExpectedStatus @(200)

        $correctOption = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/questions/{questionId}/options' -Path ('/api/v1/questions/{0}/options' -f $state.questionId) -Token $state.admin.accessToken -Body @{
            text    = 'Correct option'
            ordinal = 1
            correct = $true
        } -ExpectedStatus @(200, 201)
        $state.correctOptionId = $correctOption.id

        $wrongOption = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/questions/{questionId}/options' -Path ('/api/v1/questions/{0}/options' -f $state.questionId) -Token $state.admin.accessToken -Body @{
            text    = 'Wrong option'
            ordinal = 2
            correct = $false
        } -ExpectedStatus @(200, 201)
        $state.wrongOptionId = $wrongOption.id

        $questionOptions = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/questions/{questionId}/options' -Path ('/api/v1/questions/{0}/options' -f $state.questionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $questionOptions -PropertyName 'id' -ExpectedValue $state.correctOptionId)) 'Correct option is missing from options list.'

        $optionById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/questions/options/{optionId}' -Path ('/api/v1/questions/options/{0}' -f $state.correctOptionId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($optionById.id -eq $state.correctOptionId) 'Option lookup returned wrong entity.'

        $updatedOption = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/questions/options/{optionId}' -Path ('/api/v1/questions/options/{0}' -f $state.correctOptionId) -Token $state.admin.accessToken -Body @{
            text    = 'Correct option updated'
            ordinal = 1
            correct = $true
        } -ExpectedStatus @(200)
        Assert-True ($updatedOption.text -eq 'Correct option updated') 'Option update did not persist.'
        $state.correctOptionId = $updatedOption.id

        $selectionRules = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/assessments/{assessmentId}/selection-rules' -Path ('/api/v1/assessments/{0}/selection-rules' -f $state.assessmentId) -Token $state.admin.accessToken -Body @(
            @{
                courseArticleId             = $state.articleId
                questionCount               = 1
                textQuestionCount           = 0
                singleAnswerQuestionCount   = 1
                multipleAnswerQuestionCount = 0
                ordinal                     = 1
            }
        ) -ExpectedStatus @(200)
        Assert-True ((As-Array $selectionRules).Count -eq 1) 'Selection rules were not saved.'

        $selectionRulesList = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/{assessmentId}/selection-rules' -Path ('/api/v1/assessments/{0}/selection-rules' -f $state.assessmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $selectionRulesList).Count -eq 1) 'Selection rules list is empty.'

        $importDocxPath = Join-Path ([System.IO.Path]::GetTempPath()) ('smoke-import-' + $suffix + '.docx')
        New-MinimalDocx -TargetPath $importDocxPath -Paragraphs @(
            'Question 1: Select the best option',
            'Points: 2',
            'A) Wrong',
            'B) Right',
            'Answer: B',
            '',
            'Question 2: Type the keyword',
            'Answer: Java'
        )

        try {
            $importResult = Invoke-MultipartApi -CanonicalPath '/api/v1/questions/import' -Path '/api/v1/questions/import' -Token $state.admin.accessToken -Fields @{
                assessmentId          = $state.assessmentId
                courseArticleId = $state.articleId
            } -FileFieldName 'file' -FilePath $importDocxPath -FileContentType 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' -ExpectedStatus @(200)
            Assert-True ($importResult.importedQuestions -ge 1) 'DOCX import did not create any questions.'
        } finally {
            if (Assessment-Path $importDocxPath) {
                Remove-Item $importDocxPath -Force
            }
        }

        $now = [DateTime]::UtcNow
        $assignment = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/{assessmentId}/assignments' -Path ('/api/v1/assessments/{0}/assignments' -f $state.assessmentId) -Token $state.admin.accessToken -Body @{
            scope             = 3
            courseVersionId   = $null
            courseArticleId   = $state.articleId
            availableFromUtc  = $now.AddMinutes(-10).ToString('o')
            availableUntilUtc = $now.AddDays(1).ToString('o')
            status            = 2
        } -ExpectedStatus @(200, 201)
        $state.assessmentAssignmentId = $assignment.id

        $assignments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/assignments' -Path ('/api/v1/assessments/assignments?assessmentId={0}&courseArticleId={1}' -f $state.assessmentId, $state.articleId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $assignments -PropertyName 'id' -ExpectedValue $state.assessmentAssignmentId)) 'Assessment assignment is missing from assignments list.'

        $assignmentById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}' -Path ('/api/v1/assessments/assignments/{0}' -f $state.assessmentAssignmentId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($assignmentById.id -eq $state.assessmentAssignmentId) 'Assessment assignment lookup returned wrong entity.'

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}' -Path ('/api/v1/assessments/assignments/{0}' -f $state.assessmentAssignmentId) -Token $state.admin.accessToken -Body @{
            scope             = 3
            courseVersionId   = $null
            courseArticleId   = $state.articleId
            availableFromUtc  = $now.AddMinutes(-15).ToString('o')
            availableUntilUtc = $now.AddDays(2).ToString('o')
            status            = 2
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}/status' -Path ('/api/v1/assessments/assignments/{0}/status' -f $state.assessmentAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 1
        } -ExpectedStatus @(200)
        $null = Invoke-Api -Method 'PUT' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}/status' -Path ('/api/v1/assessments/assignments/{0}/status' -f $state.assessmentAssignmentId) -Token $state.admin.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(200)

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}/attempts' -Path ('/api/v1/assessments/assignments/{0}/attempts' -f $state.assessmentAssignmentId) -Token $state.employee.accessToken -Body @{
            personId                      = $state.employee.personId
            mentoringAssignmentEnrollmentId = $state.enrollmentId
        } -ExpectedStatus @(403)

        $directAttempt = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/assignments/{assignmentId}/attempts' -Path ('/api/v1/assessments/assignments/{0}/attempts' -f $state.assessmentAssignmentId) -Token $state.admin.accessToken -Body @{
            personId                      = $state.employee.personId
            mentoringAssignmentEnrollmentId = $state.enrollmentId
        } -ExpectedStatus @(200, 201)
        $state.directAttemptId = $directAttempt.id

        $attempts = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/attempts' -Path ('/api/v1/assessments/attempts?assessmentAssignmentId={0}&personId={1}' -f $state.assessmentAssignmentId, $state.employee.personId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $attempts -PropertyName 'id' -ExpectedValue $state.directAttemptId)) 'Direct attempt is missing from attempts list.'

        $attemptById = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}' -Path ('/api/v1/assessments/attempts/{0}' -f $state.directAttemptId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ($attemptById.id -eq $state.directAttemptId) 'Attempt lookup returned wrong entity.'

        $responsesBefore = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/responses' -Path ('/api/v1/assessments/attempts/{0}/responses' -f $state.directAttemptId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $responsesBefore).Count -eq 0) 'Direct attempt unexpectedly already had responses.'

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/responses' -Path ('/api/v1/assessments/attempts/{0}/responses' -f $state.directAttemptId) -Token $state.employee.accessToken -Body @{
            assessmentQuestionId    = $state.questionId
            answerText        = $null
            selectedOptionIds = @($state.correctOptionId)
        } -ExpectedStatus @(403)

        $submittedResponse = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/responses' -Path ('/api/v1/assessments/attempts/{0}/responses' -f $state.directAttemptId) -Token $state.admin.accessToken -Body @{
            assessmentQuestionId    = $state.questionId
            answerText        = $null
            selectedOptionIds = @($state.correctOptionId)
            awardedPoints     = $null
            correct           = $null
        } -ExpectedStatus @(200, 201)
        Assert-True ($submittedResponse.id -gt 0) 'Response submission did not return response id.'

        $responsesAfter = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/responses' -Path ('/api/v1/assessments/attempts/{0}/responses' -f $state.directAttemptId) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $responsesAfter).Count -ge 1) 'Responses list is empty after submission.'

        $selectedOptions = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/assessments/responses/{responseId}/selected-options' -Path ('/api/v1/assessments/responses/{0}/selected-options' -f $submittedResponse.id) -Token $state.admin.accessToken -ExpectedStatus @(200)
        Assert-True ((As-Array $selectedOptions).Count -eq 1) 'Selected option list does not contain the submitted option.'

        $null = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/complete' -Path ('/api/v1/assessments/attempts/{0}/complete' -f $state.directAttemptId) -Token $state.employee.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(403)

        $completedAttempt = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/assessments/attempts/{attemptId}/complete' -Path ('/api/v1/assessments/attempts/{0}/complete' -f $state.directAttemptId) -Token $state.admin.accessToken -Body @{
            status = 2
        } -ExpectedStatus @(200)
        Assert-True ($completedAttempt.status -eq 2) 'Attempt completion did not set completed status.'
    }

    Run-Step 'Public learning flows and mentor result views' {
        $publicSkill = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/public/learning/skills/{skillId}' -Path ('/api/v1/public/learning/skills/{0}' -f $state.skillId) -Token $state.employee.accessToken -ExpectedStatus @(200)
        Assert-True ($publicSkill.id -eq $state.skillId) 'Public skill lookup returned wrong entity.'

        $publicArticles = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/public/learning/skills/{skillId}/articles' -Path ('/api/v1/public/learning/skills/{0}/articles' -f $state.skillId) -Token $state.employee.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $publicArticles -PropertyName 'id' -ExpectedValue $state.articleId)) 'Public article list does not contain the smoke article.'

        $publicArticle = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/public/learning/articles/{articleId}' -Path ('/api/v1/public/learning/articles/{0}' -f $state.articleId) -Token $state.employee.accessToken -ExpectedStatus @(200)
        Assert-True ($publicArticle.id -eq $state.articleId) 'Public article lookup returned wrong entity.'

        $publicAssessmentsForArticle = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/public/learning/articles/{articleId}/assessments' -Path ('/api/v1/public/learning/articles/{0}/assessments' -f $state.articleId) -Token $state.employee.accessToken -ExpectedStatus @(200)
        $publicAssessmentRow = Find-ItemByProperty -Items $publicAssessmentsForArticle -PropertyName 'assignmentId' -ExpectedValue $state.assessmentAssignmentId
        Assert-True ($null -ne $publicAssessmentRow) 'Public article assessments do not contain the active assessment assignment.'

        $publicAssessment = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/public/learning/assessments/{assessmentId}' -Path ('/api/v1/public/learning/assessments/{0}' -f $state.assessmentId) -Token $state.employee.accessToken -ExpectedStatus @(200)
        Assert-True ($publicAssessment.assignmentId -eq $state.assessmentAssignmentId) 'Public assessment metadata returned wrong assignment.'
        Assert-True ($publicAssessment.attemptsRemaining -ge 1) 'Public assessment metadata returned no remaining attempts.'

        $startedPublicAttempt = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/public/learning/assessment-assignments/{assignmentId}/attempts/start' -Path ('/api/v1/public/learning/assessment-assignments/{0}/attempts/start' -f $state.assessmentAssignmentId) -Token $state.employee.accessToken -ExpectedStatus @(200, 201)
        $state.publicAttemptId = $startedPublicAttempt.attemptId
        Assert-True ($state.publicAttemptId -gt 0) 'Public attempt start did not return attemptId.'

        $publicQuestion = (As-Array $startedPublicAttempt.questions | Select-Object -First 1)
        Assert-True ($null -ne $publicQuestion) 'Started public attempt returned no questions.'

        $publicAttemptSubmit = Invoke-Api -Method 'POST' -CanonicalPath '/api/v1/public/learning/attempts/{attemptId}/submit' -Path ('/api/v1/public/learning/attempts/{0}/submit' -f $state.publicAttemptId) -Token $state.employee.accessToken -Body @{
            questionIds       = @($publicQuestion.id)
            answers           = @($null)
            selectedOptionIds = @(@($state.correctOptionId))
        } -ExpectedStatus @(200, 201)
        Assert-True ($publicAttemptSubmit.correctCount -ge 1) 'Submitting started public attempt did not mark the correct answer.'

        $mentorSkills = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/skills' -Path '/api/v1/results/mentor/skills' -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentorSkills -PropertyName 'id' -ExpectedValue $state.skillId)) 'Mentor skills do not contain the smoke skill.'

        $mentorArticles = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/articles' -Path ('/api/v1/results/mentor/articles?skillId={0}' -f $state.skillId) -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentorArticles -PropertyName 'id' -ExpectedValue $state.articleId)) 'Mentor articles do not contain the smoke article.'

        $mentorAssessments = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/assessments' -Path ('/api/v1/results/mentor/assessments?articleId={0}' -f $state.articleId) -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentorAssessments -PropertyName 'id' -ExpectedValue $state.assessmentId)) 'Mentor assessments do not contain the smoke assessment.'

        $mentorTeams = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/teams' -Path ('/api/v1/results/mentor/teams?assessmentId={0}' -f $state.assessmentId) -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentorTeams -PropertyName 'id' -ExpectedValue $state.teamId)) 'Mentor teams do not contain the smoke team.'

        $mentorEmployees = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/employees' -Path ('/api/v1/results/mentor/employees?teamId={0}' -f $state.teamId) -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($null -ne (Find-ItemByProperty -Items $mentorEmployees -PropertyName 'id' -ExpectedValue $state.employee.personId)) 'Mentor employees do not contain the smoke employee.'

        $mentorData = Invoke-Api -Method 'GET' -CanonicalPath '/api/v1/results/mentor/data' -Path ('/api/v1/results/mentor/data?skillId={0}&articleId={1}&assessmentId={2}&teamId={3}&employeeId={4}' -f $state.skillId, $state.articleId, $state.assessmentId, $state.teamId, $state.employee.personId) -Token $state.mentor.accessToken -ExpectedStatus @(200)
        Assert-True ($mentorData.stats.total -ge 1) 'Mentor result data does not contain any completed answers.'
    }

    $missingOps = New-Object System.Collections.ArrayList
    foreach ($operation in $expectedOps) {
        if (-not $hitOps.Contains($operation)) {
            $null = $missingOps.Add($operation)
        }
    }

    $summary = [pscustomobject]@{
        baseUrl            = $BaseUrl
        expectedOperations = $expectedOps.Count
        executedOperations = $hitOps.Count
        missingOperations  = @($missingOps)
        createdEntities    = [pscustomobject]@{
            newUserId        = $state.newUserId
            departmentId        = $state.departmentId
            teamId          = $state.teamId
            skillId        = $state.skillId
            templateId       = $state.templateId
            versionId        = $state.versionId
            articleId        = $state.articleId
            assessmentId           = $state.assessmentId
            assessmentAssignmentId = $state.assessmentAssignmentId
            directAttemptId  = $state.directAttemptId
            publicAttemptId  = $state.publicAttemptId
        }
        steps = $stepResults
    }

    $summary | ConvertTo-Json -Depth 8

    if ($missingOps.Count -gt 0) {
        throw ('Not all /api/v1 operations were exercised. Missing: {0}' -f ($missingOps -join '; '))
    }
} finally {
    $client.Dispose()
}
