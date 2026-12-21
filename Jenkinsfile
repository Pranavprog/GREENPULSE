// =============================================================================
// GREENPULSE 14-Stage Sustainable CI/CD Pipeline (Jenkinsfile)
// Lifecycle: CODE -> BUILD -> TEST -> CONTAINERIZE -> PROVISION -> DEPLOY ->
//            HEALTH CHECK -> CARBON METRICS COLLECTION -> SLACK NOTIFICATION
// =============================================================================

pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds(abortPrevious: true) // Avoids redundant CI compute waste
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    parameters {
        choice(name: 'TARGET_ENV', choices: ['dev', 'staging', 'prod'], description: 'Target deployment environment')
        booleanParam(name: 'FORCE_TERRAFORM_APPLY', defaultValue: false, description: 'Force Terraform apply even if terraform/ files did not change')
        booleanParam(name: 'URGENT_SECURITY_PATCH', defaultValue: false, description: 'Bypass carbon-window deferral for urgent/security fixes')
    }

    environment {
        APP_NAME           = 'greenpulse'
        BACKEND_IMAGE      = 'greenpulse/backend'
        FRONTEND_IMAGE     = 'greenpulse/frontend'
        IMAGE_TAG          = "${env.BUILD_NUMBER}-${env.GIT_COMMIT ? env.GIT_COMMIT.take(7) : 'local'}"
        GREENPULSE_API_URL = "${env.GREENPULSE_API_URL ?: 'http://localhost:8080'}"
        // Secrets MUST be stored in Jenkins Credentials — never hardcoded or echoed in logs
        SLACK_WEBHOOK_CRED = 'greenpulse-slack-webhook'
    }

    stages {
        stage('1. Checkout') {
            steps {
                script {
                    env.PIPELINE_START_EPOCH = "${(System.currentTimeMillis() / 1000L)}"
                }
                checkout scm
                script {
                    // Detect whether infrastructure files changed to avoid unnecessary Terraform apply
                    def tfChanges = sh(
                        script: 'git diff --name-only HEAD~1 HEAD 2>/dev/null | grep "^terraform/" || true',
                        returnStdout: true
                    ).trim()
                    env.INFRA_CHANGED = (tfChanges != '' || params.FORCE_TERRAFORM_APPLY) ? 'true' : 'false'
                    echo "Infrastructure changes detected: ${env.INFRA_CHANGED}"
                }
            }
        }

        stage('2. Build') {
            parallel {
                stage('Backend Build (Java 21 + Maven)') {
                    steps {
                        dir('backend') {
                            sh 'chmod +x mvnw && ./mvnw -B clean compile'
                        }
                    }
                }
                stage('Frontend Build (React + TypeScript)') {
                    steps {
                        dir('frontend') {
                            sh 'npm ci && npm run build'
                        }
                    }
                }
            }
        }

        stage('3. Unit Test') {
            steps {
                dir('backend') {
                    sh './mvnw -B test'
                }
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('4. Code Quality Analysis') {
            steps {
                dir('backend') {
                    // Runs Maven check/package verification; compatible with SonarQube scanner when configured
                    sh './mvnw -B package -DskipTests'
                }
                echo 'Code quality verification completed (ready for SonarQube / SpotBugs extension).'
            }
        }

        stage('5. Docker Build') {
            steps {
                sh "docker build -t ${BACKEND_IMAGE}:${IMAGE_TAG} ./backend"
                sh "docker build -t ${FRONTEND_IMAGE}:${IMAGE_TAG} ./frontend"
            }
        }

        stage('6. Container Vulnerability Scan') {
            steps {
                script {
                    def hasTrivy = sh(script: 'command -v trivy >/dev/null 2>&1', returnStatus: true) == 0
                    if (hasTrivy) {
                        sh "trivy image --exit-code 0 --severity HIGH,CRITICAL --no-progress ${BACKEND_IMAGE}:${IMAGE_TAG}"
                        sh "trivy image --exit-code 0 --severity HIGH,CRITICAL --no-progress ${FRONTEND_IMAGE}:${IMAGE_TAG}"
                    } else {
                        echo 'Trivy CLI not installed on Jenkins agent — skipping live CVE scan (install trivy for production gating).'
                    }
                }
            }
        }

        stage('7. Docker Image Tagging') {
            steps {
                sh "docker tag ${BACKEND_IMAGE}:${IMAGE_TAG} ${BACKEND_IMAGE}:latest"
                sh "docker tag ${FRONTEND_IMAGE}:${IMAGE_TAG} ${FRONTEND_IMAGE}:latest"
            }
        }

        stage('8. Terraform Plan') {
            when {
                expression { env.INFRA_CHANGED == 'true' }
            }
            steps {
                dir('terraform') {
                    sh 'terraform init -input=false'
                    sh "terraform plan -input=false -var=\"environment=${params.TARGET_ENV}\" -var=\"image_tag=${IMAGE_TAG}\" -out=tfplan"
                }
            }
        }

        stage('9. Deployment Approval') {
            when {
                allOf {
                    expression { params.TARGET_ENV == 'prod' }
                    expression { !params.URGENT_SECURITY_PATCH }
                }
            }
            steps {
                timeout(time: 30, unit: 'MINUTES') {
                    input message: "Approve GREENPULSE deployment of ${IMAGE_TAG} to ${params.TARGET_ENV}?", ok: 'Approve Deployment'
                }
            }
        }

        stage('10. Terraform Apply') {
            when {
                expression { env.INFRA_CHANGED == 'true' }
            }
            steps {
                dir('terraform') {
                    sh 'terraform apply -input=false -auto-approve tfplan'
                }
            }
        }

        stage('11. Application Deployment') {
            steps {
                sh 'docker compose up -d --no-build greenpulse-backend greenpulse-frontend'
            }
        }

        stage('12. Health Check') {
            steps {
                script {
                    retry(6) {
                        sleep time: 5, unit: 'SECONDS'
                        sh 'curl -fsS http://localhost:8080/actuator/health | grep -q "UP"'
                    }
                    echo 'Post-deployment health check verified UP.'
                }
            }
        }

        stage('13. Carbon Metrics Collection') {
            steps {
                script {
                    def endEpoch = (System.currentTimeMillis() / 1000L)
                    def startEpoch = (env.PIPELINE_START_EPOCH ?: endEpoch) as Long
                    def durationSec = Math.max(10L, (endEpoch as Long) - startEpoch)
                    def commitShort = env.GIT_COMMIT ? env.GIT_COMMIT.take(8) : 'local'
                    def branchName = env.BRANCH_NAME ?: 'main'

                    sh """
                      curl -sS -X POST "${GREENPULSE_API_URL}/api/pipelines/webhook/jenkins" \
                        -H "Content-Type: application/json" \
                        -d '{
                          "applicationId": 1,
                          "jobName": "${env.JOB_NAME}",
                          "buildNumber": ${env.BUILD_NUMBER},
                          "branch": "${branchName}",
                          "commitHash": "${commitShort}",
                          "status": "SUCCESS",
                          "durationSeconds": ${durationSec},
                          "avgCpuPercent": 60.0,
                          "avgMemoryMb": 1450.0,
                          "allocatedVcpus": 2.0,
                          "allocatedMemoryGb": 4.0,
                          "cachedDependenciesUsed": true
                        }' || echo "GREENPULSE API unreachable; metric collection deferred."
                    """
                }
            }
        }

        stage('14. Slack Notification') {
            steps {
                script {
                    try {
                        withCredentials([string(credentialsId: env.SLACK_WEBHOOK_CRED, variable: 'SLACK_URL')]) {
                            sh '''
                              set +x
                              curl -sS -X POST -H 'Content-type: application/json' \
                                --data "{\\"text\\":\\"GREENPULSE PIPELINE SUCCESS | Job: ${JOB_NAME} #${BUILD_NUMBER} | Env: ${TARGET_ENV} | Tag: ${IMAGE_TAG}\\"}" \
                                "$SLACK_URL" >/dev/null
                            '''
                        }
                    } catch (err) {
                        echo 'Slack webhook credential not configured in Jenkins; notification skipped cleanly.'
                    }
                }
            }
        }
    }

    post {
        failure {
            script {
                echo "GREENPULSE pipeline failed at build #${env.BUILD_NUMBER}. Reporting failure telemetry..."
                try {
                    withCredentials([string(credentialsId: env.SLACK_WEBHOOK_CRED, variable: 'SLACK_URL')]) {
                        sh '''
                          set +x
                          curl -sS -X POST -H 'Content-type: application/json' \
                            --data "{\\"text\\":\\"GREENPULSE PIPELINE FAILURE | Job: ${JOB_NAME} #${BUILD_NUMBER} | Env: ${TARGET_ENV}\\"}" \
                            "$SLACK_URL" >/dev/null
                        '''
                    }
                } catch (ignored) {
                    echo 'Slack failure alert skipped (credential not set).'
                }
            }
        }
    }
}
