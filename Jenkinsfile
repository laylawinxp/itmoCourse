pipeline {
    agent {
        docker {
            image 'gradle:8.5-jdk17'
            args '--privileged -v /dev/shm:/dev/shm'
            reuseNode true
        }
    }

    options {
        timestamps()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '10'))
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
        retry(2)
        ansiColor('xterm')
    }

    parameters {
        choice(name: 'BROWSER', choices: ['chrome', 'firefox', 'edge'], description: 'Browser for UI tests')
        booleanParam(name: 'HEADLESS', defaultValue: true, description: 'Run browser headless')
        choice(name: 'TEST_SCOPE', choices: ['all', 'ui', 'api'], description: 'Test scope')
        string(name: 'BRANCH', defaultValue: 'main', description: 'Branch to build')
        booleanParam(name: 'GENERATE_ALLURE', defaultValue: true, description: 'Generate Allure report')
        string(name: 'MAIL_TO', defaultValue: 'laylawinxp@mail.ru', description: 'Email recipient')
    }

    environment {
        GRADLE_OPTS = '-Dorg.gradle.daemon=false -Dorg.gradle.parallel=true -Dorg.gradle.caching=true'
        SELENIDE_BROWSER = "${params.BROWSER}"
        SELENIDE_HEADLESS = "${params.HEADLESS}"
        MAIL_FROM = 'laylawinxp@mail.ru'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout([
                    $class: 'GitSCM',
                    branches: [[name: "*/${params.BRANCH}"]],
                    userRemoteConfigs: [[url: env.GIT_URL ?: scm.userRemoteConfigs[0].url]]
                ])
                sh 'git rev-parse --short HEAD > .git-sha'
                script {
                    env.GIT_SHA = readFile('.git-sha').trim()
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${params.BRANCH}@${env.GIT_SHA}"
                    currentBuild.description = "Scope=${params.TEST_SCOPE}, browser=${params.BROWSER}, headless=${params.HEADLESS}"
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
                sh './gradlew clean testClasses --no-daemon'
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
                                sh '''
                                    ./gradlew uiTest --no-daemon \
                                      -Dselenide.browser=${SELENIDE_BROWSER} \
                                      -Dselenide.headless=${SELENIDE_HEADLESS} \
                                      -Dselenide.baseUrl=https://www.saucedemo.com
                                '''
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
                                sh './gradlew apiTest --no-daemon'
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
                sh './gradlew jacocoTestReport --no-daemon'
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
                    sh './gradlew allureReport --no-daemon'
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

        stage('Archive Artifacts') {
            steps {
                archiveArtifacts(
                    artifacts: 'build/reports/**/*,build/test-results/**/*,build/allure-results/**/*',
                    allowEmptyArchive: true,
                    fingerprint: true,
                    onlyIfSuccess: false
                )
            }
        }

        stage('Manual Approve') {
            when {
                branch 'main'
            }
            steps {
                input(
                    message: 'Publish reports and continue?',
                    ok: 'Yes',
                    submitter: 'admin,qa-lead',
                    submitterParameter: 'APPROVER'
                )
                echo "Approved by: ${env.APPROVER}"
            }
        }
    }

    post {
        always {
            cleanWs()
        }
        success {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build succeeded: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: "Build: ${env.BUILD_URL}\nScope: ${params.TEST_SCOPE}\nBrowser: ${params.BROWSER}\nAllure: ${env.BUILD_URL}allure",
                mimeType: 'text/plain'
            )
        }
        unstable {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build unstable: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: "Build: ${env.BUILD_URL}\nSome tests failed.\nScope: ${params.TEST_SCOPE}\nBrowser: ${params.BROWSER}",
                mimeType: 'text/plain'
            )
        }
        failure {
            emailext(
                from: env.MAIL_FROM,
                to: params.MAIL_TO,
                subject: "Build failed: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                body: "Build: ${env.BUILD_URL}\nConsole: ${env.BUILD_URL}console\nScope: ${params.TEST_SCOPE}\nBrowser: ${params.BROWSER}",
                mimeType: 'text/plain'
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
    }
}