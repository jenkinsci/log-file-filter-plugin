/*
 See the documentation for more options:
 https://github.com/jenkins-infra/pipeline-library/
*/
buildPlugin(
  useContainerAgent: true,
  configurations: [
    [platform: 'linux', jdk: 21],
    [platform: 'windows', jdk: 17],
    [platform: 'linux', jdk: 25, jenkins: '2.580.3'], // Jenkins LTS compatibility
])
