// UP Keyboard (com.unplugged.keyboard). Same pipeline as up_welcome_app: build the image from the
// Dockerfile when it changed, then hand the build to the shared DeploymentHelper/AndroidBuilderTest
// job, which builds, signs with the Unplugged app key (not the platform key) and publishes to JFrog.
//
// Builds automatically on main and on version branches (v<major>.<odd minor>.0, where
// every merge is a new patch). UNP-<number>... branches are built by hand with "Build with
// Parameters". The shared builder writes the version into app/build.gradle.kts itself:
// versionCode is always a time in epoch seconds, and versionName too on version and UNP branches.
// Only the versionName in app/build.gradle.kts counts, and only on main.
//
// The voice model is a Git LFS file, and the builder's checkout doesn't fetch those. The release build
// downloads it in checkVoiceModel (app/build.gradle.kts), with the git-lfs from the Docker image.
//
// This repository is public: no passwords, tokens or server addresses in this file. The address of
// Vault comes from the VAULT_ADDR variable of the Jenkins folder (or Jenkins itself). Nothing here
// needs JFrog: the shared builder has its address, user and password.
//
// Production only. The environment checkboxes look like the other apps' CI, with development and
// staging greyed out: a booleanParam cannot be disabled, so they are one Active Choices HTML parameter.
def ENVIRONMENTS_FORM = '''
def row = { String name, String desc, boolean enabled ->
  "<div class='jenkins-checkbox'><input type='checkbox' id='env-${name}'" + (enabled ? " name='value'" : " disabled") + ">" +
  "<label for='env-${name}'>${name}</label></div><div class='jenkins-form-description'>${desc}</div>"
}
return row('BUILD_DEVELOPMENT', 'Not built for this app (production only)', false) +
       row('BUILD_STAGING', 'Not built for this app (production only)', false) +
       row('BUILD_PRODUCTION', 'Build the production environment (signs with the production key)', true)
'''

pipeline {
    agent {
        kubernetes {
            cloud 'K8S-DEV'
            inheritFrom 'k8s-dev'
            defaultContainer 'agent'
        }
    }

    options {
        ansiColor('xterm')
        skipDefaultCheckout(false)
        disableConcurrentBuilds()
    }

    environment {
        REPO = sh(script: 'echo $GIT_URL | awk -F/ \'{print $NF}\' | sed -e "s/.git$//"', returnStdout: true).trim()
        GIT_ORG = sh(script: 'echo $GIT_URL | awk -F/ \'{print $4}\'', returnStdout: true).trim()
        SHORT_HASH = sh(script: 'git rev-parse --short=6 HEAD', returnStdout: true).trim()
        BRANCH_SHORT = sh(script: 'echo $BRANCH_NAME | sed -e "s/origin\\///" -e "s/feature\\///" -e "s/bugfix\\///"', returnStdout: true).trim()
        REGISTRY = 'ghcr.io'
        SIGNING_JOB_PATH = 'DeploymentHelper/SignAPK'
    }

    stages {
        stage('Pre-check Branch') {
            steps {
                script {
                    // Read before properties(): afterwards params answers with the new definitions.
                    def isManualBuild = currentBuild.getBuildCauses('hudson.model.Cause$UserIdCause').size() > 0
                    // ENVIRONMENTS posts the production checkbox only: 'true' when ticked.
                    def wantsProd = isManualBuild ? (params.ENVIRONMENTS ?: '').toString().split(',').contains('true') : true
                    properties([
                        parameters([
                            [$class: 'DynamicReferenceParameter', name: 'ENVIRONMENTS', choiceType: 'ET_FORMATTED_HTML', omitValueField: true,
                             referencedParameters: '', description: 'Environments to build (this app: production only)',
                             script: [$class: 'GroovyScript',
                                      fallbackScript: [classpath: [], sandbox: true, script: "return ''"],
                                      script: [classpath: [], sandbox: true, script: ENVIRONMENTS_FORM]]]
                        ])
                    ])

                    // Version branches (v<major>.<minor>.0, at the top level: no folder) build automatically too:
                    // every merge is a new patch.
                    boolean isVersionBranch = env.BRANCH_NAME ==~ /v[0-9]+\.[0-9]+\.[0-9]+/
                    if (env.BRANCH_NAME != 'main' && !isVersionBranch && !isManualBuild) {
                        echo "⏭️ Skipping automatic build for branch '${env.BRANCH_NAME}'. Only main and version branches build automatically."
                        // Stays SUCCESS: NOT_BUILT or error() shows as a failed check on GitHub.
                        currentBuild.description = "⏭️ Skipped: Auto-build only for main and version branches"
                        env.SKIP_BUILD = 'true'
                        return
                    }
                    if (!wantsProd) {
                        currentBuild.result = 'ABORTED'
                        currentBuild.description = "❌ Nothing selected: tick BUILD_PRODUCTION"
                        error("❌ No environment selected. Tick BUILD_PRODUCTION (the first run after a form change only registers the form).")
                    }

                    echo "✅ Proceeding with build for branch: ${env.BRANCH_NAME} | production"
                }
            }
        }

        stage('Initialize Variables') {
            when { expression { env.SKIP_BUILD != 'true' } }
            steps {
                withFolderProperties {
                    script {
                        env.ORGANIZATION = env.GIT_ORG
                        echo "🏢 Organization: ${env.ORGANIZATION}"

                        // One image per Dockerfile content, shared by every branch that has it.
                        env.DOCKER_TAG = 'df-' + sh(script: 'git hash-object Dockerfile', returnStdout: true).trim().take(12)
                        env.DOCKER_IMAGE_BASE = "${env.REGISTRY}/${env.GIT_ORG}/${env.REPO}"
                        env.DOCKER_IMAGE_FULL = "${env.DOCKER_IMAGE_BASE}:${env.DOCKER_TAG}"

                        echo "🐳 Docker image will be: ${env.DOCKER_IMAGE_FULL}"
                    }
                }
            }
        }

        stage('🔐 Authenticate to Docker Registry') {
            when { expression { env.SKIP_BUILD != 'true' } }
            steps {
                withFolderProperties {
                    script {
                        if (!env.VAULT_ADDR) {
                            error "VAULT_ADDR is not set. Add it to the properties of the Jenkins folder (see the README)."
                        }
                        withCredentials([[$class: 'VaultTokenCredentialBinding', addrVariable: 'VAULT_ADDR', credentialsId: 'jenkins_vault_github_token', tokenVariable: 'VAULT_TOKEN', vaultAddr: env.VAULT_ADDR]]) {
                            def credentialsPath = "/up-secrets/unplugged/jenkins/up_service_installer/credentials/docker/${env.REGISTRY}/${env.ORGANIZATION}"
                            def dockerCredentials = sh(script: "vault kv get -field=credentials_id ${credentialsPath}", returnStdout: true).trim()

                            if (!dockerCredentials) {
                                error "No Docker credentials found in Vault for ${env.REGISTRY}/${env.ORGANIZATION}."
                            }

                            env.DOCKER_CREDENTIALS_ID = dockerCredentials
                            echo "✅ Retrieved Docker credentials from Vault"
                        }
                    }
                }
            }
        }

        stage('Check Image') {
            when { expression { env.SKIP_BUILD != 'true' } }
            steps {
                script {
                    def exists = false
                    docker.withRegistry("https://${env.REGISTRY}", env.DOCKER_CREDENTIALS_ID) {
                        exists = sh(script: "docker manifest inspect ${env.DOCKER_IMAGE_FULL} > /dev/null 2>&1", returnStatus: true) == 0
                    }
                    env.BUILD_IMAGE = (!exists).toString()
                    echo "🐳 ${env.DOCKER_IMAGE_FULL}: ${exists ? 'already built' : 'not built yet'}"
                }
            }
        }

        stage('Docker Build & Push') {
            when {
                environment name: 'BUILD_IMAGE', value: 'true'
            }
            steps {
                withFolderProperties {
                    script {
                        echo "🔨 Building Docker image: ${env.DOCKER_IMAGE_FULL}"

                        docker.withRegistry("https://${env.REGISTRY}", env.DOCKER_CREDENTIALS_ID) {
                            // No JFrog secret: the Dockerfile downloads only the public Android SDK and NDK.
                            def dockerImage = docker.build("${env.DOCKER_IMAGE_FULL}", "--no-cache .")

                            dockerImage.push(env.DOCKER_TAG)
                            // Only the default branch moves :latest, so a branch build never replaces it.
                            if (env.BRANCH_NAME in ['main', 'master']) { dockerImage.push('latest') }
                            echo "✅ Docker image built and pushed: ${env.DOCKER_TAG}"
                            env.DOCKER_IMAGE_BUILT = 'true'
                        }
                    }
                }
            }
        }

        stage('Android Build Pipeline') {
            when { expression { env.SKIP_BUILD != 'true' } }
            steps {
                script {
                    def dockerImage = env.DOCKER_IMAGE_FULL
                    echo "🐳 Selected Docker image: ${dockerImage}"

                    def flavor = 'production'
                    echo "🏗️ Building flavor: ${flavor}"

                    def buildResult = build job: 'DeploymentHelper/AndroidBuilderTest',
                        parameters: [
                            string(name: 'DOCKER_IMAGE', value: dockerImage),
                            string(name: 'REPO_NAME', value: env.REPO),
                            string(name: 'BRANCH_NAME', value: env.BRANCH_NAME),
                            string(name: 'BRANCH_SHORT', value: env.BRANCH_SHORT),
                            string(name: 'GIT_URL', value: env.GIT_URL),
                            // The exact commit this run checked out, so the builder can't pick up a later push.
                            string(name: 'GIT_SHA', value: env.GIT_COMMIT),
                            string(name: 'PARENT_BUILD_NUMBER', value: env.BUILD_NUMBER),
                            string(name: 'PARENT_JOB_NAME', value: env.JOB_NAME),
                            string(name: 'SIGNING_JOB_PATH', value: env.SIGNING_JOB_PATH),
                            string(name: 'FLAVOR', value: flavor),
                            // Preinstalled, but signed with the Unplugged app key like the store. With the
                            // platform key it could not update the keyboard on phones already out there.
                            booleanParam(name: 'PLATFORM', value: false)
                        ],
                        wait: true,
                        propagate: true

                    if (buildResult.result == 'SUCCESS') {
                        echo "✅ Android build completed successfully"

                        copyArtifacts projectName: 'DeploymentHelper/AndroidBuilderTest',
                                     selector: specific("${buildResult.number}"),
                                     filter: 'build-results.json',
                                     optional: true

                        if (fileExists('build-results.json')) {
                            def results = readJSON file: 'build-results.json'
                            env.ANDROID_BUILDER_NUMBER = results.androidBuilderNumber
                            env.DEBUG_SIGNED = results.debugSigned
                            env.RELEASE_SIGNED = results.releaseSigned
                            env.NEW_VERSION_NAME = results.version
                            env.DEBUG_JFROG_URL = results.debugJFrogUrl ?: ''
                            env.DEBUG_JFROG_FILE_NAME = results.debugJFrogFileName ?: ''
                            env.RELEASE_JFROG_URL = results.releaseJFrogUrl ?: ''
                            env.RELEASE_JFROG_FILE_NAME = results.releaseJFrogFileName ?: ''
                            env.HAS_DEBUG_JFROG_UPLOAD = results.hasDebugJFrogUpload ?: 'false'
                            env.HAS_RELEASE_JFROG_UPLOAD = results.hasReleaseJFrogUpload ?: 'false'

                            env.BUILT_FLAVOR = results.flavor ?: flavor

                            echo "📊 Build Results:"
                            echo "   Flavor: ${env.BUILT_FLAVOR}"
                            echo "   Version: ${env.NEW_VERSION_NAME}"
                            echo "   Debug Signed: ${env.DEBUG_SIGNED}"
                            echo "   Release Signed: ${env.RELEASE_SIGNED}"
                            echo "   Debug JFrog: ${env.HAS_DEBUG_JFROG_UPLOAD}"
                            echo "   Release JFrog: ${env.HAS_RELEASE_JFROG_UPLOAD}"
                        } else {
                            echo "⚠️ build-results.json not found"
                        }
                    } else {
                        error "❌ Android build failed: ${buildResult.result}"
                    }
                }
            }
        }
    }
    post {
        success {
            script {
                if (env.SKIP_BUILD != 'true') {
                    echo "✅ Pipeline completed successfully"

                    currentBuild.description = """
                        ✅ Success | ${env.BUILT_FLAVOR ?: 'production'} | v${env.NEW_VERSION_NAME ?: 'unknown'}
                        🐛 Debug: ${env.DEBUG_SIGNED == 'true' ? '✅' : '❌'}
                        🚀 Release: ${env.RELEASE_SIGNED == 'true' ? '✅' : '❌'}
                        📦 JFrog: ${(env.HAS_DEBUG_JFROG_UPLOAD == 'true' || env.HAS_RELEASE_JFROG_UPLOAD == 'true') ? '✅' : '⏭️'}
                    """.stripIndent()
                }
            }
        }
        failure {
            script {
                echo "❌ Pipeline failed"
                currentBuild.description = "❌ Build Failed"
            }
        }
        always {
            cleanWs(notFailBuild: true)
        }
    }
}
