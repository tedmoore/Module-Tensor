StateSaver {
	const <stateLoad = \stateLoad;
	const <systemLoad = \systemLoad;
	const <active = \active;
	var <saveItems, <>parent, <>identifier, <win, stateStores, <recallButtons;

	createRecallButtons {
		arg nButtons = 5;

		stateStores = Array.newClear(nButtons);

		recallButtons = nButtons.collect{
			arg i;
			MT_Toggle(
				parent: this,
				identifier: "storeRecall%".format(i).asSymbol,
				states: [
					[i,ModuleTensor.colors[\recall],ModuleTensor.colors[\store]],
					[i,ModuleTensor.colors[\store],ModuleTensor.colors[\recall]]
				],
				action: {
					arg but;

					if(HIDManager.keyModifiersState == 131072){
						// shift was held
						stateStores[i] = nil;
						but.value_(0);
					}{
						if(but.value.asBoolean){
							// store
							stateStores[i] = this.save;
							but.value_(1);
						}{
							// recall
							this.load(stateStores[i],StateSaver.stateLoad);
							but.value_(1);
						}
					}
				},
				synthParamTarget: SynthParamTarget()
			)
			.isSystemLoadable_(false)
			.isStateLoadable_(false)
			.maxWidth_(40)
			.minWidth_(20)
		};

		^HLayout(*recallButtons.collect{arg b; HLayout(b,b.createAssignmentButton.maxWidth_(20))})
	}

	updateStateStoreButtons {
		if(stateStores.isKindOf(Array) && recallButtons.isKindOf(Array)){
			min(stateStores.size,recallButtons.size).do{
				arg i;
				recallButtons[i].value_(stateStores[i].notNil.asInteger);
			};
		}
	}

	recurseAddress {
		if(parent.isNil){
			^"/" ++ identifier;
		}{
			if(parent.class.superclasses.includes(StateSaver)){
				^parent.recurseAddress ++ "/" ++ identifier;
			}{
				// var a = "/notAStateSaver/" ++ identifier;
				// "% % is not a subclass of StateSaver. Address will be: %".format(thisMethod,parent,a).warn;
				// ^a;
				^"/" ++ identifier;
			}
		}
	}

	checkMakeSaveItems {
		saveItems = saveItems ? OrderedIdentityDictionary.new;
	}

	addSaveItem {
		arg identifier, item;
		this.checkMakeSaveItems;
		saveItems[identifier.asSymbol] = item;
	}

	removeSaveItem {
		arg identifier;
		this.checkMakeSaveItems;
		saveItems.remove(identifier.asSymbol);
	}

	save {
		var dict = IdentityDictionary.new;

		this.checkMakeSaveItems;

		saveItems.keysValuesDo{ arg identifier, item; dict[identifier] = item.save };

		if(win.notNil){ dict[\winBounds] = win.bounds };

		dict[\stateStores] = stateStores;

		^dict;
	}

	load {
		arg dict, mode;

		this.checkMakeSaveItems;

		saveItems.keysValuesDo{
			arg identifier, item;
			if(dict.includesKey(identifier)){ item.load(dict[identifier], mode) };
		};

		if(mode == StateSaver.systemLoad){
			stateStores = dict[\stateStores];
			this.updateStateStoreButtons;
		};
	}

	loadWinBounds {
		arg dict;  // no mode needed as this should only happen on system load

		if(dict.includesKey(\winBounds) && win.notNil){
			win.bounds_(dict[\winBounds]);
		};

		saveItems.keysValuesDo{
			arg identifier, item;
			if(dict.includesKey(identifier)){
				item.loadWinBounds(dict[identifier]);
			};
		};
	}
}