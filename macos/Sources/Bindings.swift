import SwiftUI

/// Whether there is something to show an alert about. Dismissing the alert clears it.
@MainActor
func isPresent<Value>(_ value: Binding<Value?>) -> Binding<Bool> {
    Binding { value.wrappedValue != nil } set: { if !$0 { value.wrappedValue = nil } }
}

@MainActor
func isPresent<Element>(_ elements: Binding<[Element]>) -> Binding<Bool> {
    Binding { !elements.wrappedValue.isEmpty } set: { if !$0 { elements.wrappedValue = [] } }
}
