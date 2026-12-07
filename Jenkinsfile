
def notifyBackend(String deploymentStatus, String message) {

    withCredentials([
        string(
            credentialsId: 'uptimeops-webhook-secret',
            variable: 'WEBHOOK_SECRET'
        )
    ]) {

        withEnv([
            "CALLBACK_STATUS=${deploymentStatus}",
            "CALLBACK_MESSAGE=${message}"
        ]) {

            sh '''
                set +x

                python3 - <<'PY'
import json
import os

payload = {
    "requestId": os.environ["REQUEST_ID"],
    "appName": os.environ["APP_NAME"],
    "buildId": os.environ["BUILD_NUMBER"],
    "buildUrl": os.environ.get("BUILD_URL"),
    "status": os.environ["CALLBACK_STATUS"],
    "commitHash": os.environ.get("COMMIT_HASH") or None,
    "imageTag": os.environ.get("IMAGE_TAG") or None,
    "namespace": os.environ.get("DEPLOY_NAMESPACE") or None,
    "serviceUrl": os.environ.get("SERVICE_URL") or None,
    "message": os.environ["CALLBACK_MESSAGE"],
    "integrationTest": False
}

with open("deployment-callback.json", "w") as file:
    json.dump(payload, file)
PY

                curl --fail --silent --show-error \
                    --max-time 20 \
                    -X POST \
                    -H "Content-Type: application/json" \
                    -H "X-UptimeOps-Webhook-Secret: $WEBHOOK_SECRET" \
                    --data-binary @deployment-callback.json \
                    "$PLATFORM_URL/api/deployments/webhook"

                rm -f deployment-callback.json
            '''
        }
    }
}


pipeline {

    agent any

    options {

        disableConcurrentBuilds()

        timestamps()

        skipDefaultCheckout(true)

        timeout(time: 90, unit: 'MINUTES')
    }

    parameters {

        string(
            name: 'REQUEST_ID',
            defaultValue: '',
            description: 'UptimeOps deployment request UUID'
        )

        string(
            name: 'REPO_URL',
            defaultValue: 'https://github.com/Shanmukha-varun/uptimeops-sample-spring-app.git',
            description: 'Approved application repository'
        )

        string(
            name: 'BRANCH',
            defaultValue: 'main',
            description: 'Application branch'
        )

        string(
            name: 'APP_NAME',
            defaultValue: 'demoshop-managed',
            description: 'Managed application name'
        )
    }

    environment {

        PLATFORM_URL = 'http://127.0.0.1:8083'

        PLATFORM_REPO = 'https://github.com/Shanmukha-varun/uptimeops-platform.git'

        PLATFORM_BRANCH = 'feat/app-core'

        DEPLOY_NAMESPACE = 'default'

        CLOUD_HOST = '40.192.100.121'

        NODE_PORT = '30081'

        COMMIT_HASH = ''

        IMAGE_TAG = ''

        SERVICE_URL = ''

        CALLBACK_STARTED = 'false'

        GODEBUG = 'http2client=0'
    }

    stages {

        stage('Validate Request') {

            steps {

                script {

                    if (!(params.REQUEST_ID ==~
                        /[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}/)) {

                        error('Invalid deployment request UUID')
                    }

                    if (params.REPO_URL !=
                        'https://github.com/Shanmukha-varun/uptimeops-sample-spring-app.git' &&
                        params.REPO_URL !=
                        'https://github.com/Shanmukha-varun/uptimeops-sample-spring-app') {

                        error('Repository is not approved')
                    }

                    if (params.BRANCH != 'main') {

                        error('Only main branch is approved')
                    }

                    if (params.APP_NAME != 'demoshop-managed') {

                        error('Application is not approved')
                    }

                    echo 'Deployment request validated'
                }
            }
        }

        stage('Checkout Source') {

            steps {

                deleteDir()

                script {

                    notifyBackend(
                        'BUILDING',
                        'Checking out application source code'
                    )

                    env.CALLBACK_STARTED = 'true'
                }

                dir('source') {

                    git branch: 'main',
                        url: params.REPO_URL

                    script {

                        env.COMMIT_HASH = sh(
                            script: 'git rev-parse HEAD',
                            returnStdout: true
                        ).trim()
                    }
                }

                dir('platform') {

                    git branch: env.PLATFORM_BRANCH,
                        url: env.PLATFORM_REPO
                }

                echo "Application commit: ${env.COMMIT_HASH}"
            }
        }

        stage('Maven Build') {

            steps {

                dir('source') {

                    sh '''
                        mvn -B clean compile
                    '''
                }
            }
        }

        stage('Automated Tests') {

            steps {

                script {

                    notifyBackend(
                        'TESTING',
                        'Executing application unit tests'
                    )
                }

                dir('source') {

                    sh '''
                        mvn -B test
                    '''
                }
            }

            post {

                always {

                    junit(
                        testResults: 'source/target/surefire-reports/*.xml',
                        allowEmptyResults: true
                    )
                }
            }
        }

        stage('Docker Build') {

            steps {

                withCredentials([

                    usernamePassword(
                        credentialsId: 'uptimeops-dockerhub',
                        usernameVariable: 'DOCKER_USER',
                        passwordVariable: 'DOCKER_TOKEN'
                    )
                ]) {

                    script {

                        env.IMAGE_TAG = sh(

                            script: '''
                                set +x

                                USERNAME=$(printf '%s' "$DOCKER_USER" | tr '[:upper:]' '[:lower:]')

                                SHORT_COMMIT=$(printf '%s' "$COMMIT_HASH" | cut -c1-12)

                                printf '%s/uptimeops-sample:%s-%s' \
                                    "$USERNAME" \
                                    "$SHORT_COMMIT" \
                                    "$BUILD_NUMBER"
                            ''',

                            returnStdout: true

                        ).trim()
                    }
                }

                dir('source') {

                    sh '''
                        docker build \
                            --pull \
                            -t "$IMAGE_TAG" \
                            .
                    '''
                }

                echo "Built image: ${env.IMAGE_TAG}"
            }
        }

        stage('Trivy Security Scan') {

            steps {

                script {

                    notifyBackend(
                        'SCANNING',
                        'Scanning container image using Trivy'
                    )

                    int scanExit = sh(

                        script: '''
                            bash platform/security/scan-image.sh \
                                "$IMAGE_TAG" \
                                trivy-image-report.json
                        ''',

                        returnStatus: true
                    )

                    int policyExit

                    if (scanExit != 0) {

                        sh '''
                            python3 - <<'PY'
import json

with open("trivy-summary.json", "w") as file:
    json.dump({
        "status": "ERROR",
        "counts": {
            "CRITICAL": None,
            "HIGH": None,
            "MEDIUM": None,
            "LOW": None,
            "UNKNOWN": None
        },
        "error": "Trivy scanner failed"
    }, file)
PY
                        '''

                        policyExit = 2

                    } else {

                        policyExit = sh(

                            script: '''
                                python3 platform/security/parse-trivy.py \
                                    trivy-image-report.json \
                                    > trivy-summary.json
                            ''',

                            returnStatus: true
                        )
                    }

                    sh 'cat trivy-summary.json'

                    withCredentials([

                        string(
                            credentialsId: 'uptimeops-webhook-secret',
                            variable: 'WEBHOOK_SECRET'
                        )
                    ]) {

                        sh '''
                            set +x

                            python3 - <<'PY'
import json
import os
import subprocess

with open("trivy-summary.json") as file:
    summary = json.load(file)

counts = summary.get("counts", {})

version = subprocess.check_output(
    ["trivy", "--version"],
    text=True
).splitlines()[0]

payload = {
    "requestId": os.environ["REQUEST_ID"],
    "imageTag": os.environ["IMAGE_TAG"],
    "scannerVersion": version[:50],
    "criticalCount": counts.get("CRITICAL"),
    "highCount": counts.get("HIGH"),
    "mediumCount": counts.get("MEDIUM"),
    "lowCount": counts.get("LOW"),
    "unknownCount": counts.get("UNKNOWN"),
    "status": summary["status"],
    "message": summary.get(
        "error",
        "Container vulnerability assessment completed"
    )
}

with open("security-callback.json", "w") as file:
    json.dump(payload, file)
PY

                            curl --fail --silent --show-error \
                                --max-time 20 \
                                -X POST \
                                -H "Content-Type: application/json" \
                                -H "X-UptimeOps-Webhook-Secret: $WEBHOOK_SECRET" \
                                --data-binary @security-callback.json \
                                "$PLATFORM_URL/api/security-scans/webhook"

                            rm -f security-callback.json
                        '''
                    }

                    if (policyExit != 0) {

                        error(
                            "Security gate blocked deployment. Exit code: ${policyExit}"
                        )
                    }

                    // Independently verify the parser decision.

                    sh '''
                        python3 - <<'PY'
import json

with open("trivy-summary.json") as file:
    report = json.load(file)

assert report["status"] in ("PASS", "WARN")

assert report["counts"]["CRITICAL"] == 0

print("Jenkins security gate approved")
PY
                    '''

                    echo 'Container approved by security policy'
                }
            }

            post {

                always {

                    archiveArtifacts(
                        artifacts: 'trivy-image-report.json,trivy-summary.json',
                        allowEmptyArchive: true
                    )
                }
            }
        }

        stage('Publish Docker Image') {

            steps {

                withCredentials([

                    usernamePassword(
                        credentialsId: 'uptimeops-dockerhub',
                        usernameVariable: 'DOCKER_USER',
                        passwordVariable: 'DOCKER_TOKEN'
                    )
                ]) {

                    sh '''
                        set +x

                        export DOCKER_CONFIG="$(mktemp -d)"

                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT

                        printf '%s' "$DOCKER_TOKEN" | \
                            docker login \
                                --username "$DOCKER_USER" \
                                --password-stdin

                        docker push "$IMAGE_TAG"

                        docker logout
                    '''
                }
            }
        }

        stage('Deploy to Kubernetes') {

            steps {

                script {

                    // Backend independently enforces the security gate.

                    notifyBackend(
                        'DEPLOYING',
                        'Applying Kubernetes deployment manifests'
                    )
                }

                withCredentials([

                    file(
                        credentialsId: 'uptimeops-kubeconfig',
                        variable: 'KUBECONFIG'
                    )
                ]) {

                    sh '''
                        set -eu

                        mkdir -p rendered-manifests

                        envsubst '${APP_NAME} ${IMAGE_TAG}' \
                            < platform/k8s/deployment.yaml \
                            > rendered-manifests/deployment.yaml

                        envsubst '${APP_NAME} ${NODE_PORT}' \
                            < platform/k8s/service.yaml \
                            > rendered-manifests/service.yaml

                        envsubst '${APP_NAME}' \
                            < platform/k8s/hpa.yaml \
                            > rendered-manifests/hpa.yaml

                        kubectl --request-timeout=15s \
                            apply -n "$DEPLOY_NAMESPACE" \
                            -f rendered-manifests/

                        kubectl \
                            rollout status \
                            deployment/"$APP_NAME" \
                            -n "$DEPLOY_NAMESPACE" \
                            --timeout=180s

                        kubectl --request-timeout=15s \
                            get deployment,svc,hpa \
                            -n "$DEPLOY_NAMESPACE"
                    '''
                }
            }
        }

        stage('Verify Application Health') {

            steps {

                script {

                    env.SERVICE_URL =
                        "http://${env.CLOUD_HOST}:${env.NODE_PORT}"

                    notifyBackend(
                        'VERIFYING',
                        'Verifying cloud application health'
                    )
                }

                sh '''
                    set -eu

                    VERIFIED=0

                    for attempt in $(seq 1 12)
                    do

                        echo "Health verification attempt: $attempt"

                        if curl --fail --silent --show-error \
                            --connect-timeout 5 \
                            --max-time 10 \
                            "$SERVICE_URL/actuator/health" \
                            -o health-result.json

                        then

                            if python3 -c '
import json
import sys

with open("health-result.json") as file:
    result = json.load(file)

sys.exit(0 if result.get("status") == "UP" else 1)
'
                            then

                                VERIFIED=1

                                break

                            fi
                        fi

                        sleep 5

                    done

                    if [ "$VERIFIED" -ne 1 ]
                    then
                        echo "Application health verification failed"
                        exit 1
                    fi

                    cat health-result.json

                    echo "Cloud application verified healthy"
                '''
            }
        }

        stage('Deployment Completed') {

            steps {

                script {

                    notifyBackend(
                        'SUCCESS',
                        'Application deployed and verified healthy on AWS Kubernetes'
                    )
                }

                echo "Application available at ${env.SERVICE_URL}"
            }
        }
    }

    post {

        failure {

            script {

                if (env.CALLBACK_STARTED == 'true') {

                    try {

                        notifyBackend(
                            'FAILED',
                            'Jenkins pipeline failed. Inspect build console and artifacts.'
                        )

                    } catch (Exception ex) {

                        echo 'Unable to report failure to UptimeOps'
                    }
                }
            }
        }

        aborted {

            script {

                if (env.CALLBACK_STARTED == 'true') {

                    try {

                        notifyBackend(
                            'CANCELLED',
                            'Jenkins pipeline was cancelled'
                        )

                    } catch (Exception ex) {

                        echo 'Unable to report cancellation'
                    }
                }
            }
        }

        success {

            echo 'UptimeOps deployment completed successfully'
        }

        always {

            archiveArtifacts(
                artifacts: 'rendered-manifests/*.yaml,health-result.json',
                allowEmptyArchive: true
            )

            echo 'UptimeOps pipeline execution finished'
        }
    }
}
