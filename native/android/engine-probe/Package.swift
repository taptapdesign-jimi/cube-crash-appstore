// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "StackToSixAndroidEngineProbe",
    platforms: [.macOS(.v13)],

    products: [
        .executable(name: "AndroidEngineProbe", targets: ["AndroidEngineProbe"]),
        .library(name: "StackToSixAndroidRuntime", type: .dynamic, targets: ["AndroidJNI", "AndroidWorldBridge"])
    ],
    dependencies: [
        .package(path: "../../gameplay-core"),
        .package(path: "../../gameplay-state")
    ],
    targets: [
        .target(name: "AndroidJNI"),
        .target(
            name: "AndroidWorldBridge",
            dependencies: [
                .product(name: "StackToSixGameplay", package: "gameplay-core"),
                .product(name: "StackToSixNativeState", package: "gameplay-state")
            ]
        ),
        .executableTarget(
            name: "AndroidEngineProbe",
            dependencies: [
                "AndroidWorldBridge",
                .product(name: "StackToSixGameplay", package: "gameplay-core"),
                .product(name: "StackToSixNativeState", package: "gameplay-state")
            ]
        )
    ]
)
