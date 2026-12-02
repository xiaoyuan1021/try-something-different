import XCTest

final class MenuJourneyTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUpWithError() throws {
        continueAfterFailure = false
        app.launch()
    }

    private func element(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: identifier).firstMatch
    }

    private func tap(_ identifier: String) {
        let target = element(identifier)
        XCTAssertTrue(target.waitForExistence(timeout: 15), "Missing \(identifier)")
        target.tap()
    }

    func testSelectedCardSurvivesRelaunch() {
        tap("homeDrinks")
        tap("foodFilterImages")
        let title = element("foodTitle")
        XCTAssertTrue(title.waitForExistence(timeout: 15))
        tap("feedNext")
        expectation(for: NSPredicate(format: "enabled == true"), evaluatedWith: element("feedPrevious"))
        waitForExpectations(timeout: 10)
        let selectedTitle = title.label
        XCTAssertFalse(selectedTitle.isEmpty)
        tap("foodOpenImages")
        XCTAssertTrue(element("loadedBundleImage").waitForExistence(timeout: 15))
        tap("pictureZoom")
        tap("pictureReset")
        tap("pictureBack")
        tap("foodPick")
        let latest = element("historyTitle-0")
        XCTAssertTrue(latest.waitForExistence(timeout: 10))
        XCTAssertTrue(latest.label.contains(selectedTitle))

        app.terminate()
        app.launch()
        tap("homeHistory")
        XCTAssertTrue(latest.waitForExistence(timeout: 10))
        XCTAssertTrue(latest.label.contains(selectedTitle))
    }

    func testOfflineMenuSheetOpens() {
        tap("homeAtlas")
        tap("atlasRow-0")
        XCTAssertTrue(element("loadedBundleImage").waitForExistence(timeout: 15))
        tap("pictureZoom")
        tap("pictureReset")
        tap("pictureBack")
        XCTAssertTrue(element("atlasRow-0").waitForExistence(timeout: 10))
    }
}
