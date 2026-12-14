pipeline {
    agent { label 'linux' }

    options {
        timestamps()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '10'))
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
        retry(2)
        ansiColor('xterm')
    }

    tools {
        jdk 'jdk21'
    }

    parameters {
        gitParameter(
            name: 'BRANCH_NAME',
            type: 'PT_BRANCH',
            branchFilter: 'origin/(.*)',
            defaultValue: 'origin/main',
            selectedValue: 'DEFAULT',
            sortMode: 'DESCENDING_SMART',
            description: 'Branch to build'
        )
        choice(name: 'BROWSER', choices: ['chrome', 'firefox', 'edge'], description: 'Browser for UI tests')
        booleanParam(name: 'HEADLESS', defaultValue: true, description: 'Run browser headless')
        choice(name: 'TEST_SCOPE', choices: ['all', 'ui', 'api'], description: 'Test scope')
        string(name: 'RETRY_COUNT', defaultValue: '2', description: 'Retry count on failure')
        booleanParam(name: 'USE_SELENOID', defaultValue: true, description: 'Run UI tests via Selenoid')
        string(name: 'SELENOID_URL', defaultValue: 'http://192.168.0.102:4444/wd/hub', description: 'Selenoid URL')
        booleanParam(name: 'GENERATE_ALLURE', defaultValue: true, description: 'Generate Allure report')
        string(name: 'MAIL_TO', defaultValue: 'laylawinxp@mail.ru', description: 'Email recipient')
    }

    environment {
        GRADLE_OPTS = '-Dorg.gradle.daemon=false -Dorg.gradle.parallel=true -Dorg.gradle.caching=true'
        SELENIDE_BROWSER = "${params.BROWSER}"
        SELENIDE_HEADLESS = "${params.HEADLESS}"
        SELENOID_URL_ENV = "${params.SELENOID_URL}"
        MAIL_FROM = 'laylawinxp@mail.ru'
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    def targetBranch = params.BRANCH_NAME
                    if (targetBranch.startsWith('origin/')) {
                        targetBranch = targetBranch.substring(7)
                    }

                    checkout([$class: 'GitSCM',
                              branches: [[name: "*/${targetBranch}"]],
                              userRemoteConfigs: [[url: env.GIT_URL ?: scm.userRemoteConfigs[0].url]]
                    ])

                    env.GIT_COMMIT_SHORT = sh(
                        script: 'git rev-parse --short HEAD',
                        returnStdout: true
                    ).trim()

                    env.TARGET_BRANCH = targetBranch
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${targetBranch}@${env.GIT_COMMIT_SHORT}"
                    currentBuild.description = "Scope=${params.TEST_SCOPE}, browser=${params.BROWSER}, headless=${params.HEADLESS}, selenoid=${params.USE_SELENOID}"
                }
            }
        }

        stage('Prepare') {
            steps {
                sh '''
                    chmod +x gradlew || true
                    ./gradlew --version
                '''
            }
        }

        stage('Compile') {
            steps {
                sh './gradlew clean testClasses --no-daemon --console=plain'
            }
        }

        stage('Tests') {
            parallel {
                stage('UI Tests') {
                    when {
                        expression { params.TEST_SCOPE == 'all' || params.TEST_SCOPE == 'ui' }
                    }
                    steps {
                        catchError(buildResult: 'UNSTABLE', stageResult: 'FAILURE') {
                            timeout(time: 30, unit: 'MINUTES') {
                                retry(params.RETRY_COUNT.toInteger()) {
                                    script {
                                        def selenoidArgs = ""
                                        if (params.USE_SELENOID) {
                                            selenoidArgs = "-Dselenide.remote=${env.SELENOID_URL_ENV} -Dselenide.browser=${SELENIDE_BROWSER} -Dselenide.headless=${SELENIDE_HEADLESS}"
                                        } else {
                                            selenoidArgs = "-Dselenide.browser=${SELENIDE_BROWSER} -Dselenide.headless=${SELENIDE_HEADLESS}"
                                        }
                                        sh "./gradlew uiTest --no-daemon --console=plain ${selenoidArgs} -Dselenide.baseUrl=https://www.saucedemo.com"
                                    }
                                }
                            }
                        }
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: 'build/test-results/uiTest/*.xml'
                        }
                    }
                }

                stage('API Tests') {
                    when {
                        expression { params.TEST_SCOPE == 'all' || params.TEST_SCOPE == 'api' }
                    }
                    steps {
                        catchError(buildResult: 'UNSTABLE', stageResult: 'FAILURE') {
                            timeout(time: 15, unit: 'MINUTES') {
                                retry(params.RETRY_COUNT.toInteger()) {
                                    sh './gradlew apiTest --no-daemon --console=plain'
                                }
                            }
                        }
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: 'build/test-results/apiTest/*.xml'
                        }
                    }
                }
            }
        }

        stage('JaCoCo Report') {
            steps {
                sh './gradlew jacocoTestReport --no-daemon --console=plain'
            }
            post {
                always {
                    publishHTML(target: [
                        allowMissing: true,
                        alwaysLinkToLastBuild: true,
                        keepAll: true,
                        reportDir: 'build/reports/jacoco/test/html',
                        reportFiles: 'index.html',
                        reportName: 'JaCoCo Coverage Report'
                    ])
                }
            }
        }

        stage('Allure Report') {
            when {
                expression { params.GENERATE_ALLURE }
            }
            steps {
                catchError(buildResult: 'UNSTABLE', stageResult: 'FAILURE') {
                    sh './gradlew allureReport --no-daemon --console=plain'
                }
            }
            post {
                always {
                    allure([
                        includeProperties: false,
                        jdk: '',
                        properties: [],
                        reportBuildPolicy: 'ALWAYS',
                        results: [[path: 'build/allure-results']]
                    ])
                }
            }
        }

        stage('Assemble') {
            when {
                expression { currentBuild.result == null || currentBuild.result == 'SUCCESS' }
            }
            steps {
                sh './gradlew assemble --no-daemon --console=plain'
                archiveArtifacts artifacts: 'build/libs/*.jar', fingerprint: true, allowEmptyArchive: true
            }
        }

        stage('Archive Artifacts') {
            steps {
                archiveArtifacts(
                    artifacts: 'build/reports/**/*,build/test-results/**/*,build/allure-results/**/*',
                    allowEmptyArchive: true,
                    fingerprint: true,
                    onlyIfSuccessful: false
                )
            }
        }
    }

    post {
        always {
            recordCoverage(tools: [[parser: 'JACOCO', pattern: '**/build/reports/jacoco/**/*.xml']])
        }
        success {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build succeeded: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: """Status: ${currentBuild.currentResult}
Project: ${env.JOB_NAME}
Build: ${env.BUILD_NUMBER}
Branch: ${env.TARGET_BRANCH}
Commit: ${env.GIT_COMMIT_SHORT}
Scope: ${params.TEST_SCOPE}
Browser: ${params.BROWSER}
Selenoid: ${params.USE_SELENOID}
URL: ${env.BUILD_URL}
Allure: ${env.BUILD_URL}allure""",
                mimeType: 'text/plain',
                attachLog: true
            )
        }
        unstable {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build unstable: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: """Status: ${currentBuild.currentResult}
Project: ${env.JOB_NAME}
Build: ${env.BUILD_NUMBER}
Branch: ${env.TARGET_BRANCH}
Commit: ${env.GIT_COMMIT_SHORT}
Scope: ${params.TEST_SCOPE}
Browser: ${params.BROWSER}
Selenoid: ${params.USE_SELENOID}
URL: ${env.BUILD_URL}
Some tests failed.""",
                mimeType: 'text/plain',
                attachLog: true
            )
        }
        failure {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build failed: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: """Status: ${currentBuild.currentResult}
Project: ${env.JOB_NAME}
Build: ${env.BUILD_NUMBER}
Branch: ${env.TARGET_BRANCH}
Commit: ${env.GIT_COMMIT_SHORT}
Scope: ${params.TEST_SCOPE}
Browser: ${params.BROWSER}
Selenoid: ${params.USE_SELENOID}
URL: ${env.BUILD_URL}
Console: ${env.BUILD_URL}console""",
                mimeType: 'text/plain',
                attachLog: true
            )
        }
        aborted {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build aborted: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: "Build: ${env.BUILD_URL}",
                mimeType: 'text/plain'
            )
        }
        cleanup {
            cleanWs()
        }
    }
}