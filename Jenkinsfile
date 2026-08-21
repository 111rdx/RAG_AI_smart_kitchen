pipeline {
    agent any
    tools {
        jdk 'jdk17'
    }
    environment {
        APP_PORT = 11396
    }
    stages {
        stage('build') {
            steps {
                script {
                    sh 'mvn clean test'
                }
            }
        }

        stage('deploy') {
            steps {
                script {
                    withCredentials([
                        string(credentialsId: 'server-396-mysql-url', variable: 'MYSQL_URL'),
                        usernamePassword(credentialsId: 'server-396-mysql', usernameVariable: 'MYSQL_USERNAME', passwordVariable: 'MYSQL_PASSWORD'),
                        usernamePassword(credentialsId: 'server-396-rabbitmq', usernameVariable: 'RABBITMQ_USERNAME', passwordVariable: 'RABBITMQ_PASSWORD'),
                        string(credentialsId: 'server-396-elasticsearch-password', variable: 'ELASTICSEARCH_PASSWORD')
                    ]) {
                        sh '''
                            docker compose -f compose.yml -f compose.app.yml -f compose.prod.yml up -d --build redis rabbitmq elasticsearch
                            docker compose -f compose.yml -f compose.app.yml -f compose.prod.yml up -d --build app
                            docker compose -f compose.yml -f compose.app.yml -f compose.prod.yml ps
                        '''
                    }
                }
            }
        }
    }
}
